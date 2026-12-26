package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Правила [StitchCount]: значение не бывает отрицательным. */
class StitchCountTest {

    /** Ноль допустим, отрицательное значение — нет. */
    @Test
    fun negativeValueIsRejected() {
        assertEquals(0, StitchCount.create(0).value)
        assertEquals(42, StitchCount.createOrNull(42)?.value)
        assertThrows(IllegalArgumentException::class.java) { StitchCount.create(-1) }
        assertNull(StitchCount.createOrNull(-1))
        assertEquals(StitchCount.ZERO, StitchCount.createOrDefault(-1))
    }
}
