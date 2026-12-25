package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Тесты для [Span] (>= 1).
 */
class SpanTest {

    /** Ширина 1 допустима. */
    @Test
    fun create_withOne_returnsOne() {
        assertEquals(1, Span.create(1).value)
    }

    /** Нулевая ширина бросает исключение. */
    @Test(expected = IllegalArgumentException::class)
    fun create_withZero_throws() {
        Span.create(0)
    }

    /** Отрицательная ширина бросает исключение. */
    @Test(expected = IllegalArgumentException::class)
    fun create_withNegative_throws() {
        Span.create(-1)
    }

    /** Для нуля возвращается null. */
    @Test
    fun createOrNull_withZero_returnsNull() {
        assertNull(Span.createOrNull(0))
    }

    /** Нулевая ширина заменяется единицей. */
    @Test
    fun createOrDefault_withZero_returnsOne() {
        assertEquals(Span.ONE, Span.createOrDefault(0))
    }
}
