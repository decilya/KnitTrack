package com.knittrack.app.domain.model

import com.knittrack.app.domain.service.TimerState

/**
 * Показания часов телефона в один момент.
 *
 * @property monotonic Миллисекунды с загрузки телефона: перевод часов на них не влияет, перезагрузка обнуляет.
 * @property wallClock Обычные часы (Unix epoch): переживают перезагрузку, но их можно перевести.
 * @property bootCount Номер загрузки телефона.
 */
data class ClockReading(
    val monotonic: Long,
    val wallClock: Long,
    val bootCount: Int
) {
    /** Между показаниями [earlier] и этими телефон перезагружали. */
    fun isRebootedSince(earlier: ClockReading): Boolean =
        bootCount != earlier.bootCount || monotonic < earlier.monotonic
}

/**
 * Идущая сессия таймера: сколько накоплено и когда это измерено.
 *
 * Хранится в настройках, чтобы время пережило смерть процесса и перезагрузку.
 *
 * @property state Идёт таймер или стоит на паузе.
 * @property sessionStartTime Начало сессии по обычным часам.
 * @property elapsedMillis Время вязания, накопленное к моменту [measuredAt].
 * @property measuredAt Показания часов при последнем измерении.
 */
data class TimerSnapshot(
    val state: TimerState,
    val sessionStartTime: Long,
    val elapsedMillis: Long,
    val measuredAt: ClockReading
) {

    /** Время вязания к моменту [now] в пределах одной загрузки телефона; на паузе не растёт. */
    fun elapsedAt(now: ClockReading): Long =
        if (state == TimerState.RUNNING) elapsedMillis + (now.monotonic - measuredAt.monotonic) else elapsedMillis

    /** Фиксирует накопленное к моменту [now] и переводит таймер в [state]. */
    fun measured(now: ClockReading, state: TimerState = this.state): TimerSnapshot =
        copy(state = state, elapsedMillis = elapsedAt(now), measuredAt = now)

    /**
     * Сессия после нового запуска приложения.
     *
     * Если телефон перезагружали, время с последнего измерения берётся по обычным
     * часам, а таймер встаёт на паузу. Когда часы перевели назад, остаётся последнее
     * известное время.
     */
    fun restored(now: ClockReading): TimerSnapshot {
        if (state != TimerState.RUNNING || !now.isRebootedSince(measuredAt)) return this
        val missed = (now.wallClock - measuredAt.wallClock).coerceAtLeast(0L)
        return copy(state = TimerState.PAUSED, elapsedMillis = elapsedMillis + missed, measuredAt = now)
    }
}
