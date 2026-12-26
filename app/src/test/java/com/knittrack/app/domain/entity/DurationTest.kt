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
        assertThrows(IllegalArgumentException::class.java) { Duration.fromMillis(-1L) }
        assertNull(Duration.createOrNull(-1L))
        assertEquals(Duration.ZERO, Duration.createOrNull(0L))
    }

    /** Неполная секунда отбрасывается. */
    @Test
    fun fromMillisRoundsDownToWholeSeconds() {
        assertEquals(listOf(0L, 1L, 2L), listOf(999L, 1500L, 2999L).map { Duration.fromMillis(it).seconds })
    }
}
