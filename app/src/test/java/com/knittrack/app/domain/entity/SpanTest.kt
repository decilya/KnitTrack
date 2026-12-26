package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Правила [Span]: символ занимает хотя бы одну клетку. */
class SpanTest {

    /** Ноль и отрицательные значения недопустимы. */
    @Test
    fun spanIsAtLeastOne() {
        assertEquals(1, Span.create(1).value)
        listOf(0, -1).forEach { assertThrows(IllegalArgumentException::class.java) { Span.create(it) } }
        assertNull(Span.createOrNull(0))
        assertEquals(Span.ONE, Span.createOrDefault(0))
    }
}
