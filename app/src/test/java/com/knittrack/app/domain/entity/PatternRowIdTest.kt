package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Тесты для [PatternRowId].
 */
class PatternRowIdTest {

    /** Положительное значение сохраняется. */
    @Test
    fun create_withPositive_returnsValue() {
        assertEquals(42L, PatternRowId.create(42L).value)
    }

    /** Ноль бросает исключение. */
    @Test(expected = IllegalArgumentException::class)
    fun create_withZero_throws() {
        PatternRowId.create(0L)
    }

    /** Отрицательный идентификатор бросает исключение. */
    @Test(expected = IllegalArgumentException::class)
    fun create_withNegative_throws() {
        PatternRowId.create(-1L)
    }

    /** Константа ZERO хранит ноль. */
    @Test
    fun zero_isValidZero() {
        assertEquals(0L, PatternRowId.ZERO.value)
    }

    /** Ноль допустим: так обозначен ещё не сохранённый объект. */
    @Test
    fun createOrNull_withZero_returnsZero() {
        assertEquals(PatternRowId.ZERO, PatternRowId.createOrNull(0L))
    }

    /** Для отрицательного идентификатора возвращается null. */
    @Test
    fun createOrNull_withNegative_returnsNull() {
        assertNull(PatternRowId.createOrNull(-1L))
    }

    /** Отрицательный идентификатор заменяется нулевым. */
    @Test
    fun createOrDefault_withNegative_returnsZero() {
        assertEquals(PatternRowId.ZERO, PatternRowId.createOrDefault(-1L))
    }
}
