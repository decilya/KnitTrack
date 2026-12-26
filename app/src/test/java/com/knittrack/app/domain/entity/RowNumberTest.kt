package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Правила [RowNumber]: ряды считаются с единицы. */
class RowNumberTest {

    /** Ноль и отрицательные номера недопустимы. */
    @Test
    fun numberStartsFromOne() {
        assertEquals(1, RowNumber.create(1).value)
        listOf(0, -1).forEach { assertThrows(IllegalArgumentException::class.java) { RowNumber.create(it) } }
        assertNull(RowNumber.createOrNull(0))
        assertEquals(RowNumber.ONE, RowNumber.createOrDefault(0))
    }
}
