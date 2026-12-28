package com.knittrack.app.platform.crash

import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.knittrack.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import timber.log.Timber
import javax.inject.Inject

/** Отправляет отчёты об ошибках, только пока пользователь это разрешает. */
class CrashReports @Inject constructor(private val settingsRepository: SettingsRepository) {

    /**
     * Передаёт выбор пользователя в Firebase при запуске и при каждой перемене, пока не отменят корутину.
     *
     * Firebase сам помнит последний выбор. Поэтому, если настройки не прочитались или файл пришлось
     * создать заново, он не трогается: иначе отказ превратился бы в согласие.
     *
     * Без разрешения Firebase копит отчёты на телефоне и отправил бы их, как только разрешение вернут.
     * Поэтому накопленное удаляется.
     */
    suspend fun follow() = settingsRepository.crashReportsChoiceFlow.filterNotNull().distinctUntilChanged().collect { isEnabled ->
        crashlytics()?.run {
            setCrashlyticsCollectionEnabled(isEnabled)
            if (!isEnabled) deleteUnsentReports()
        }
    }
}

/** Дерево Timber: добавляет в отчёты Crashlytics записи уровня ERROR. Остальные записи туда не попадают. */
class CrashlyticsTree : Timber.Tree() {
    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        if (priority < Log.ERROR) return
        crashlytics()?.takeIf { it.isCrashlyticsCollectionEnabled }?.run {
            log("$tag: $message")
            t?.let(::recordException)
        }
    }
}

/** Crashlytics; null — сборка без google-services.json. Пишет в Log, а не в Timber: иначе рекурсия. */
private fun crashlytics(): FirebaseCrashlytics? = try {
    FirebaseCrashlytics.getInstance()
} catch (e: IllegalStateException) {
    Log.w("CrashReports", "Firebase not initialized", e)
    null
}
