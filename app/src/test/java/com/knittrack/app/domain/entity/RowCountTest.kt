package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Правила [RowCount]: значение не бывает отрицательным. */
class RowCountTest {

    /** Ноль допустим, отрицательное значение — нет. */
    @Test
    fun negativeValueIsRejected() {
        assertEquals(0, RowCount.create(0).value)
        assertEquals(42, RowCount.createOrNull(42)?.value)
        assertThrows(IllegalArgumentException::class.java) { RowCount.create(-1) }
        assertNull(RowCount.createOrNull(-1))
        assertEquals(RowCount.ZERO, RowCount.createOrDefault(-1))
    }
}
