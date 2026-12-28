package com.knittrack.app.core.preferences

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

/** Ключи общего DataStore настроек. */
object SettingsKeys {
    val THEME_MODE = stringPreferencesKey("theme_mode")

    /** Вибрация на прибавлении счётчика, по умолчанию включена. */
    val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")

    /** Не гасить экран на счётчике, по умолчанию включено. */
    val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")

    /** Видимость кнопки «Добавить» в LegendEditorSheet. */
    val LEGEND_ADD_BUTTON_VISIBLE = booleanPreferencesKey("legend_add_button_visible")

    /** Показан ли одноразовый туториал Pattern Editor. */
    val EDIT_TUTORIAL_SHOWN = booleanPreferencesKey("edit_tutorial_shown")

    /** Отправлять отчёты об ошибках, по умолчанию включено. */
    val CRASH_REPORTS_ENABLED = booleanPreferencesKey("crash_reports_enabled")

    /** Просили ли уже оценить приложение. */
    val REVIEW_REQUESTED = booleanPreferencesKey("review_requested")

    /**
     * Состояние таймера для персистентности (P2 таймер-персистентность).
     * Строковое имя [com.knittrack.app.domain.service.TimerState.name].
     */
    val TIMER_STATE = stringPreferencesKey("timer_state")

    /** Wall clock (Unix epoch) старта сессии. */
    val TIMER_SESSION_START_TIME = longPreferencesKey("timer_session_start_time")

    /** Время вязания, накопленное к моменту измерения, мс. */
    val TIMER_ELAPSED = longPreferencesKey("timer_elapsed")

    /** Момент измерения по монотонным часам. */
    val TIMER_MEASURED_MONOTONIC = longPreferencesKey("timer_measured_monotonic")

    /** Момент измерения по обычным часам. */
    val TIMER_MEASURED_WALL = longPreferencesKey("timer_measured_wall")

    /** Номер загрузки телефона при измерении. */
    val TIMER_BOOT_COUNT = intPreferencesKey("timer_boot_count")

    /** Проект незавершённой сессии таймера. */
    val SESSION_PROJECT_ID = longPreferencesKey("session_project_id")

    /** Ряды незавершённой сессии таймера. */
    val SESSION_ROW_COUNT = intPreferencesKey("session_row_count")
}
