package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Тесты для [PatternId].
 */
class PatternIdTest {

    /** Положительное значение сохраняется. */
    @Test
    fun create_withPositive_returnsValue() {
        assertEquals(42L, PatternId.create(42L).value)
    }

    /** Ноль бросает исключение. */
    @Test(expected = IllegalArgumentException::class)
    fun create_withZero_throws() {
        PatternId.create(0L)
    }

    /** Отрицательный идентификатор бросает исключение. */
    @Test(expected = IllegalArgumentException::class)
    fun create_withNegative_throws() {
        PatternId.create(-1L)
    }

    /** Константа ZERO хранит ноль. */
    @Test
    fun zero_isValidZero() {
        assertEquals(0L, PatternId.ZERO.value)
    }

    /** Максимальное значение Long допустимо. */
    @Test
    fun create_withMaxLong_returnsValue() {
        assertEquals(Long.MAX_VALUE, PatternId.create(Long.MAX_VALUE).value)
    }

    /** Ноль допустим: так обозначен ещё не сохранённый объект. */
    @Test
    fun createOrNull_withZero_returnsZero() {
        assertEquals(PatternId.ZERO, PatternId.createOrNull(0L))
    }

    /** Для отрицательного идентификатора возвращается null. */
    @Test
    fun createOrNull_withNegative_returnsNull() {
        assertNull(PatternId.createOrNull(-1L))
    }

    /** Отрицательный идентификатор заменяется нулевым. */
    @Test
    fun createOrDefault_withNegative_returnsZero() {
        assertEquals(PatternId.ZERO, PatternId.createOrDefault(-1L))
    }
}
