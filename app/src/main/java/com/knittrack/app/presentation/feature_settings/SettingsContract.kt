package com.knittrack.app.presentation.feature_settings

import com.knittrack.app.core.localization.LanguageOption
import com.knittrack.app.domain.entity.ThemeMode
import java.io.InputStream
import java.io.OutputStream

/**
 * Контракт для экрана настроек (MVI).
 *
 * Особенность: Action несёт потоки [OutputStream]/[InputStream] для экспорта/импорта.
 * ViewModel не знает про Uri/ContentResolver/Context, соблюдая Clean Architecture.
 *
 * Тема представлена типобезопасным enum [ThemeMode] вместо строк —
 * устранены магические строки "SYSTEM"/"LIGHT"/"DARK".
 */
object SettingsContract {

    /** Состояние экрана настроек. */
    data class State(
        val themeMode: ThemeMode = ThemeMode.SYSTEM,
        val notificationsEnabled: Boolean = true,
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

        /** Видимость кнопки «Добавить» в LegendEditorSheet (7f-D-7). */
        val legendAddButtonVisible: Boolean = true
    )

    /** Действия пользователя. */
    sealed class Action {
        /** Сменить тему. */
        data class ChangeThemeMode(val mode: ThemeMode) : Action()
        /** Включить или выключить уведомления. */
        data class ToggleNotifications(val enabled: Boolean) : Action()
        /** Показать или скрыть кнопку добавления в легенде. */
        data class ToggleLegendAddButton(val enabled: Boolean) : Action()
        /** Смена языка. Требует recreate() Activity для применения. */
        data class ChangeLanguage(val code: String) : Action()
        /** Экспортировать данные в поток. */
        data class RequestExport(val outputStream: OutputStream) : Action()
        /** Импортировать данные из потока. */
        data class ImportData(val inputStream: InputStream) : Action()
    }

    /** Одноразовые события экрана. */
    sealed class Effect {
        /** Экспорт завершён. */
        data object ExportSuccess : Effect()
        /** Экспорт не удался. */
        data object ExportError : Effect()
        /** Импорт завершён. */
        data object ImportSuccess : Effect()
        /** Импорт не удался. */
        data object ImportError : Effect()
        /** Импорт отклонён: позиции рядов бэкапа конфликтуют с локальными (нужен свежий бэкап). */
        data object ImportConflict : Effect()
        /** Требуется перезапуск Activity для применения нового языка. */
        data object RecreateActivity : Effect()
        /** Общая ошибка сохранения настройки — Snackbar с generic-текстом. */
        data object ShowError : Effect()
    }
}
