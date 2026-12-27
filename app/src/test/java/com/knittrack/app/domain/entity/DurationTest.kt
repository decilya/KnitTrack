package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Правила [Duration]. */
class DurationTest {

    /** Длительность не бывает отрицательной. */
    @Test
    fun negativeValueIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { Duration.create(-1L) }
        assertNull(Duration.createOrNull(-1L))
        assertEquals(Duration.ZERO, Duration.createOrNull(0L))
    }

    /** Часы и минуты складываются во время и читаются обратно; секунды сверх минуты отбрасываются. */
    @Test
    fun hoursAndMinutes() {
        val time = Duration.create(Duration.of(hours = 2L, minutes = 5L).seconds + 59L)

        assertEquals(listOf(2L, 5L), listOf(time.wholeHours, time.minutesOfHour))
    }

    /** Окончание — начало плюс длительность. */
    @Test
    fun endFollowsStart() {
        assertEquals(61_000L, Duration.create(60L).endAfter(startTimestamp = 1_000L))
    }
}
