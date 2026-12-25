package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Значение-объект числа петель. */
class StitchCountTest {

    /** Ноль петель допустим. */
    @Test
    fun create_withZero_returnsZero() {
        assertEquals(0, StitchCount.create(0).value)
    }

    /** Отрицательное число бросает исключение. */
    @Test(expected = IllegalArgumentException::class)
    fun create_withNegative_throws() {
        StitchCount.create(-1)
    }

    /** Отрицательное число заменяется нулём. */
    @Test
    fun createOrDefault_withNegative_returnsZero() {
        assertEquals(StitchCount.ZERO, StitchCount.createOrDefault(-5))
    }

    /** Для отрицательного числа возвращается null. */
    @Test
    fun createOrNull_withNegative_returnsNull() {
        assertNull(StitchCount.createOrNull(-5))
    }

    /** Положительное значение сохраняется. */
    @Test
    fun createOrNull_withPositive_returnsValue() {
        assertEquals(StitchCount.create(42), StitchCount.createOrNull(42))
    }
}
