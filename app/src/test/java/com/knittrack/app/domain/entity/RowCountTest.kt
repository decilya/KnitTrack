package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Значение-объект числа рядов. */
class RowCountTest {

    /** Ноль рядов допустим. */
    @Test
    fun create_withZero_returnsZero() {
        assertEquals(0, RowCount.create(0).value)
    }

    /** Отрицательное число бросает исключение. */
    @Test(expected = IllegalArgumentException::class)
    fun create_withNegative_throws() {
        RowCount.create(-1)
    }

    /** Отрицательное число заменяется нулём. */
    @Test
    fun createOrDefault_withNegative_returnsZero() {
        assertEquals(RowCount.ZERO, RowCount.createOrDefault(-5))
    }

    /** Для отрицательного числа возвращается null. */
    @Test
    fun createOrNull_withNegative_returnsNull() {
        assertNull(RowCount.createOrNull(-5))
    }

    /** Положительное значение сохраняется. */
    @Test
    fun createOrNull_withPositive_returnsValue() {
        assertEquals(RowCount.create(42), RowCount.createOrNull(42))
    }
}
