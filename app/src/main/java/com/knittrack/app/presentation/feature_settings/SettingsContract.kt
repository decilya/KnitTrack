package com.knittrack.app.presentation.feature_settings

import androidx.annotation.StringRes
import com.knittrack.app.core.localization.LanguageOption
import com.knittrack.app.domain.entity.ThemeMode
import java.io.InputStream
import java.io.OutputStream

/**
 * Контракт для экрана настроек (MVI).
 *
 * Для экспорта и импорта Action несёт способ открыть файл: про Uri и ContentResolver
 * ViewModel не знает.
 */
object SettingsContract {

    /** Состояние экрана настроек. */
    data class State(
        val themeMode: ThemeMode = ThemeMode.SYSTEM,
        val hapticsEnabled: Boolean = true,
        val keepScreenOn: Boolean = true,
        val isLoading: Boolean = true,
        val isExporting: Boolean = false,
        val isImporting: Boolean = false,
        /** Текущий код языка (например, "ru", "en"). */
        val currentLanguage: String = "",

        /**
         * Список поддерживаемых языков. Читается из resources,
         * статичен в рантайме — меняется только с новым APK.
         */
        val supportedLanguages: List<LanguageOption> = emptyList(),

        /** Видимость кнопки «Добавить» в LegendEditorSheet. */
        val legendAddButtonVisible: Boolean = true,

        /** Разрешено ли отправлять отчёты об ошибках. */
        val crashReportsEnabled: Boolean = true
    )

    /** Действия пользователя. */
    sealed class Action {
        /** Сменить тему. */
        data class ChangeThemeMode(val mode: ThemeMode) : Action()
        /** Включить или выключить вибрацию счётчика. */
        data class ToggleHaptics(val enabled: Boolean) : Action()
        /** Включить или выключить негаснущий экран на счётчике. */
        data class ToggleKeepScreenOn(val enabled: Boolean) : Action()
        /** Показать или скрыть кнопку добавления в легенде. */
        data class ToggleLegendAddButton(val enabled: Boolean) : Action()
        /** Разрешить или запретить отчёты об ошибках. */
        data class ToggleCrashReports(val enabled: Boolean) : Action()
        /** Сменить язык. Экран пересоздаст MainActivity. */
        data class ChangeLanguage(val code: String) : Action()
        /** Экспортировать данные в файл, который открывает [open]. */
        data class RequestExport(val open: () -> OutputStream?) : Action()
        /** Импортировать данные из файла, который открывает [open]. */
        data class ImportData(val open: () -> InputStream?) : Action()
    }

    /** Одноразовые события экрана. */
    sealed class Effect {
        /** Показать итог действия. */
        data class ShowMessage(@StringRes val messageRes: Int) : Effect()
    }
}
