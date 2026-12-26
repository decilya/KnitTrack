package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Инварианты содержимого и фона схемы. */
class PatternTest {

    private fun row(id: Long, number: Int) = PatternRow(PatternRowId.create(id), RowNumber.create(number))

    /** Порядок задают номера рядов, а не id. */
    @Test
    fun rowsAreOrderedByNumber() {
        val content = PatternContent(rows = listOf(row(100L, 1), row(50L, 2)))

        assertEquals(row(50L, 2), content.findRowById(PatternRowId.create(50L)))
        assertNull(content.findRowById(PatternRowId.create(99L)))
    }

    /** Ряды не по порядку, повтор номера и повтор id отвергаются. */
    @Test
    fun brokenRowOrderIsRejected() {
        val broken = mapOf(
            "не по порядку" to listOf(row(1L, 2), row(2L, 1)),
            "повтор номера" to listOf(row(1L, 1), row(2L, 1)),
            "повтор id" to listOf(row(1L, 1), row(1L, 2))
        )

        broken.forEach { (case, rows) ->
            assertThrows(case, IllegalArgumentException::class.java) { PatternContent(rows = rows) }
        }
    }

    /** Код раппорта в схеме один. */
    @Test
    fun duplicateRepeatCodeIsRejected() {
        val repeats = List(2) { PatternRepeat("A", StitchCount.create(10), RowCount.create(1)) }

        assertThrows(IllegalArgumentException::class.java) { PatternContent(repeats = repeats) }
    }

    /** Фон: масштаб положителен, числа конечны. */
    @Test
    fun brokenBackgroundIsRejected() {
        listOf(0f, Float.NaN, Float.POSITIVE_INFINITY).forEach {
            assertThrows("scale=$it", IllegalArgumentException::class.java) { PatternBackground(scale = it) }
        }
        listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY).forEach {
            assertThrows("offsetX=$it", IllegalArgumentException::class.java) { PatternBackground(offsetX = it) }
            assertThrows("offsetY=$it", IllegalArgumentException::class.java) { PatternBackground(offsetY = it) }
        }
    }

    /** Символ легенды ищется по коду. */
    @Test
    fun symbolIsFoundByCode() {
        val symbol = Symbol(
            code = "K", displayName = "Лицевая", textGlyph = "V",
            category = SymbolCategory.STANDARD, defaultColumnSpan = Span.ONE
        )
        val content = PatternContent(legend = setOf(symbol))

        assertEquals(symbol, content.findSymbolByCode("K"))
        assertNull(content.findSymbolByCode("X"))
    }
}
