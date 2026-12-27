package com.knittrack.app.domain.service

import org.junit.Assert.assertEquals
import org.junit.Test

/** Чтение сохранённого состояния таймера. */
class TimerStateTest {

    /** Испорченное значение — null, а не IDLE: иначе сбой выглядел бы остановленным таймером. */
    @Test
    fun brokenValueIsNotTakenForIdle() {
        val saved = listOf("IDLE", "RUNNING", "PAUSED", "BROKEN", "", "running")

        assertEquals(
            listOf(TimerState.IDLE, TimerState.RUNNING, TimerState.PAUSED, null, null, null),
            saved.map(TimerState::fromStringOrNull)
        )
    }
}
