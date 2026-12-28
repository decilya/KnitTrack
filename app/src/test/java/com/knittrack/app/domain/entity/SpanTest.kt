package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Правила [Span]: символ занимает хотя бы одну клетку, но не бесконечно много. */
class SpanTest {

    /** За пределами 1..MAX значения недопустимы. */
    @Test
    fun spanIsLimited() {
        assertEquals(listOf(1, Span.MAX), listOf(1, Span.MAX).map { Span.create(it).value })
        listOf(0, -1, Span.MAX + 1).forEach {
            assertThrows(IllegalArgumentException::class.java) { Span.create(it) }
            assertNull(Span.createOrNull(it))
            assertEquals(Span.ONE, Span.createOrDefault(it))
        }
    }
}
