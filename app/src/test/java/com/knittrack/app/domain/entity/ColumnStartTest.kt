package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Правила [ColumnStart]: значение не бывает отрицательным. */
class ColumnStartTest {

    /** Ноль допустим, отрицательное значение — нет. */
    @Test
    fun negativeValueIsRejected() {
        assertEquals(0, ColumnStart.create(0).value)
        assertEquals(42, ColumnStart.createOrNull(42)?.value)
        assertThrows(IllegalArgumentException::class.java) { ColumnStart.create(-1) }
        assertNull(ColumnStart.createOrNull(-1))
        assertEquals(ColumnStart.ZERO, ColumnStart.createOrDefault(-1))
    }
}
