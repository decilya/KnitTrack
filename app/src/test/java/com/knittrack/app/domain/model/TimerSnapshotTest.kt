package com.knittrack.app.domain.model

import com.knittrack.app.domain.service.TimerState
import org.junit.Assert.assertEquals
import org.junit.Test

/** Время сессии после паузы, смерти процесса и перезагрузки. */
class TimerSnapshotTest {

    private val saved = ClockReading(monotonic = 100_000L, wallClock = 1_000_000L, bootCount = 3)
    private val running = TimerSnapshot(TimerState.RUNNING, 900_000L, elapsedMillis = 60_000L, measuredAt = saved)

    /** Без перезагрузки время считается по монотонным часам, перевод обычных не важен. */
    @Test
    fun sameBootKeepsRunning() {
        val now = saved.copy(monotonic = 130_000L, wallClock = 5L)

        assertEquals(running, running.restored(now))
        assertEquals(90_000L, running.elapsedAt(now))
    }

    /** Перезагрузку видно по номеру загрузки или по обнулённым монотонным часам. */
    @Test
    fun rebootPausesWithWallClockTime() {
        val reboots = listOf(
            ClockReading(monotonic = 500_000L, wallClock = 1_045_000L, bootCount = 4),
            ClockReading(monotonic = 10L, wallClock = 1_045_000L, bootCount = 3)
        )

        reboots.forEach { now ->
            assertEquals(TimerSnapshot(TimerState.PAUSED, 900_000L, 105_000L, now), running.restored(now))
        }
    }

    /** Часы перевели назад: остаётся последнее известное время. */
    @Test
    fun rebootWithClockMovedBackKeepsLastKnownTime() {
        val now = ClockReading(monotonic = 10L, wallClock = 1L, bootCount = 4)

        assertEquals(60_000L, running.restored(now).elapsedMillis)
    }

    /** Пауза перезагрузку не замечает, и продолжение не прибавляет время паузы. */
    @Test
    fun pausedSessionSurvivesReboot() {
        val paused = running.copy(state = TimerState.PAUSED)
        val now = ClockReading(monotonic = 10L, wallClock = 9_000_000L, bootCount = 4)

        val resumed = paused.restored(now).measured(now, TimerState.RUNNING)

        assertEquals(60_000L, paused.restored(now).elapsedMillis)
        assertEquals(65_000L, resumed.elapsedAt(now.copy(monotonic = 5_010L)))
    }
}
