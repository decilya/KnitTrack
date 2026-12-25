package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Тесты для [RowNumber] (1-based).
 */
class RowNumberTest {

    /** Номер 1 допустим. */
    @Test
    fun create_withOne_returnsOne() {
        assertEquals(1, RowNumber.create(1).value)
    }

    /** Положительное значение сохраняется. */
    @Test
    fun create_withPositive_returnsValue() {
        assertEquals(10, RowNumber.create(10).value)
    }

    /** Ноль бросает исключение. */
    @Test(expected = IllegalArgumentException::class)
    fun create_withZero_throws() {
        RowNumber.create(0)
    }

    /** Отрицательный номер бросает исключение. */
    @Test(expected = IllegalArgumentException::class)
    fun create_withNegative_throws() {
        RowNumber.create(-1)
    }

    /** Для нуля возвращается null. */
    @Test
    fun createOrNull_withZero_returnsNull() {
        assertNull(RowNumber.createOrNull(0))
    }

    /** Нулевой номер ряда заменяется единицей. */
    @Test
    fun createOrDefault_withZero_returnsOne() {
        assertEquals(RowNumber.ONE, RowNumber.createOrDefault(0))
    }
}
