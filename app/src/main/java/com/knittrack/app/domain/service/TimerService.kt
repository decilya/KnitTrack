package com.knittrack.app.domain.service

import kotlinx.coroutines.flow.StateFlow

/**
 * Интерфейс для управления состоянием и логикой таймера.
 */
interface TimerService {
    val elapsedTime: StateFlow<Long>
    val state: StateFlow<TimerState>

    /** Начало сессии по обычным часам, мс; 0 — сессии нет. */
    val sessionStartTime: StateFlow<Long>

    /**
     * Становится `true` после завершения восстановления из snapshot
     * (в том числе когда восстанавливать нечего). До этого состояние таймера ещё неизвестно.
     */
    val isRestored: StateFlow<Boolean>

    /** Запускает или продолжает отсчёт. */
    fun start()
    /** Приостанавливает отсчёт. */
    fun pause()
    /** Сбрасывает таймер в исходное состояние. */
    fun reset()
}

/**
 * Состояния таймера
 */
enum class TimerState {
    IDLE,     // Остановлен
    RUNNING,  // Работает
    PAUSED;   // На паузе

    /** Фабрики для восстановления [TimerState] из строкового представления. */
    companion object {
        /**
         * Восстанавливает [TimerState] из строкового представления.
         *
         * Возвращает null при неизвестном значении — fallback на [IDLE]
         * опасен: он маскирует повреждённые данные как «таймер остановлен»,
         * хотя пользователь мог вязать. Восстановление из DataStore при
         * null обязано очистить snapshot.
         *
         * @param value Строковое значение (обычно [name]).
         * @return Соответствующий [TimerState] или null.
         */
        fun fromStringOrNull(value: String): TimerState? =
            entries.firstOrNull { it.name == value }
    }
}