package com.knittrack.app

import android.app.Application
import android.content.res.Configuration
import com.knittrack.app.core.localization.LocaleService
import com.knittrack.app.data.local.StarterPatternTranslator
import com.knittrack.app.platform.crash.CrashReports
import com.knittrack.app.platform.crash.CrashlyticsTree
import com.knittrack.app.platform.notification.TimerNotifier
import dagger.hilt.android.HiltAndroidApp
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
 * Язык читается в фоне, чтобы не задерживать запуск; до тех пор
 * [com.knittrack.app.MainActivity] держит заставку.
 */
@HiltAndroidApp
class KnitTracApplication : Application() {

    @Inject
    lateinit var localeService: LocaleService

    @Inject
    lateinit var timerNotifier: TimerNotifier

    @Inject
    lateinit var starterPatternTranslator: StarterPatternTranslator

    @Inject
    lateinit var crashReports: CrashReports

    /** Живёт, пока жив процесс; сбой одной задачи не отменяет остальные. */
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()

        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        } else {
            Timber.plant(CrashlyticsTree())
        }

        applicationScope.launch { crashReports.follow() }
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
