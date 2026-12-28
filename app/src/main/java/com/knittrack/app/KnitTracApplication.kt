package com.knittrack.app

import android.app.Application
import android.content.res.Configuration
import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.knittrack.app.core.localization.LocaleService
import com.knittrack.app.core.logging.FileLoggingTree
import com.knittrack.app.data.local.StarterPatternTranslator
import com.knittrack.app.platform.notification.TimerNotifier
import dagger.hilt.android.HiltAndroidApp
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Точка входа приложения.
 *
 * Инициализация языка запускается асинхронно в [applicationScope] — это
 * заменяет прежний `runBlocking`, который подвешивал главный поток на время
 * чтения DataStore (~50ms) и создавал jank на старте.
 *
 * Диспетчер [Dispatchers.Default]: инициализация локали не требует Main.
 * Чтение DataStore уходит на IO внутри самой библиотеки, мутация
 * Configuration и Locale.setDefault — потокобезопасны. Main-поток остаётся
 * свободным для первого кадра.
 *
 * Гарантия корректного первого кадра обеспечивается на уровне UI:
 * [com.knittrack.app.MainActivity] удерживает splash-экран, пока
 * не известен [LocaleService.language].
 */
@HiltAndroidApp
class KnitTracApplication : Application() {

    @Inject
    lateinit var localeService: LocaleService

    @Inject
    lateinit var timerNotifier: TimerNotifier

    @Inject
    lateinit var starterPatternTranslator: StarterPatternTranslator

    /**
     * Долгоживущий scope приложения. Не отменяется — живёт весь жизненный цикл
     * процесса. SupervisorJob — чтобы падение одного дочернего корутина не
     * отменяло остальные.
     *
     * Диспетчер [Dispatchers.Default], а не [Dispatchers.Main]: scope
     * предназначен для фоновой инициализации, ничего UI-специфичного здесь
     * быть не должно. Если в будущем понадобится Main — конкретная задача
     * должна явно указать его через launch(Dispatchers.Main).
     */
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()

        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        } else {
            // В release DebugTree недоступен — plant file-logger, иначе
            // все вызовы Timber.e превращаются в no-op.
            Timber.plant(FileLoggingTree(File(filesDir, "logs")))
            Timber.plant(CrashlyticsTree())
        }

        applicationScope.launch { localeService.ensureLanguageInitialized() }
        applicationScope.launch {
            // Новый язык — слежение начинается заново: канал и уведомление получают новые тексты.
            localeService.language.filterNotNull().collectLatest { timerNotifier.follow() }
        }
        applicationScope.launch { starterPatternTranslator.follow() }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        localeService.localize(this)
    }
}

/**
 * Дерево Timber, которое пересылает логи уровня ERROR и исключения в Firebase Crashlytics.
 *
 * Обычные логи не уходят (чтобы не засорять Crashlytics и не жечь квоту).
 * Работает только в release-сборках.
 */
private class CrashlyticsTree : Timber.Tree() {
    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        if (priority >= Log.ERROR) {
            try {
                val crashlytics = FirebaseCrashlytics.getInstance()
                crashlytics.log("$tag: $message")
                t?.let { crashlytics.recordException(it) }
            } catch (e: Exception) {
                // Firebase не инициализирован (нет google-services.json или это unit-тест).
                // Не используем Timber, чтобы избежать рекурсии.
                Log.w("CrashlyticsTree", "Firebase not initialized", e)
            }
        }
    }
}
