package com.knittrack.app

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.knittrack.app.core.localization.LocaleService
import com.knittrack.app.domain.repository.SettingsRepository
import com.knittrack.app.domain.entity.ThemeMode
import com.knittrack.app.presentation.navigation.AppNavHost
import com.knittrack.app.ui.theme.KnitTracTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Главная Activity приложения.
 *
 * Заставка держится, пока не прочитан язык, иначе первый экран мелькнул бы на языке
 * телефона. Сменился язык — откуда угодно — экран пересоздаётся.
 *
 * Подписка на [SettingsRepository.themeModeFlow]:
 * - ThemeMode.SYSTEM → следуем за системной темой (isSystemInDarkTheme).
 * - ThemeMode.LIGHT  → принудительно светлая.
 * - ThemeMode.DARK   → принудительно тёмная.
 * Без этой подписки выбор пользователя в настройках не влиял на UI.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var localeService: LocaleService

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        var isShown = false
        splashScreen.setKeepOnScreenCondition { !isShown }
        lifecycleScope.launch {
            val shownLanguage = localeService.language.filterNotNull().first()
            localeService.localize(this@MainActivity)
            showApp()
            isShown = true
            localeService.language.first { it != shownLanguage }
            recreate()
        }
    }

    /** Не всякая перемена настроек телефона пересоздаёт экран, а язык ресурсов сбрасывает любая. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        localeService.localize(this)
        super.onConfigurationChanged(newConfig)
    }

    private fun showApp() {
        setContent {
            val themeMode by settingsRepository.themeModeFlow.collectAsStateWithLifecycle(
                initialValue = ThemeMode.SYSTEM
            )
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            KnitTracTheme(darkTheme = darkTheme) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    AppNavHost()
                }
            }
        }
    }
}
