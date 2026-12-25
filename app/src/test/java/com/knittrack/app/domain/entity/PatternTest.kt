package com.knittrack.app.domain.entity

import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Тесты для [Pattern].
 */
class PatternTest {

    private fun basePattern(
        rows: List<PatternRow> = emptyList(),
        repeats: List<PatternRepeat> = emptyList()
    ) = Pattern(
        id = PatternId.create(1L),
        name = PatternName.create("Тест"),
        reading = PatternReading(
            technique = Technique.KNITTING,
            direction = PatternDirection.LTR,
            isReversible = false
        ),
        content = PatternContent(
            rows = rows,
            repeats = repeats
        )
    )

    @Test
    fun create_withEmptyRows_ok() {
        val pattern = basePattern()
        assertEquals(0, pattern.content.rows.size)
    }

    @Test
    fun create_withOrderedRows_ok() {
        val pattern = basePattern(
            rows = listOf(
                PatternRow(PatternRowId.create(1L), RowNumber.create(1)),
                PatternRow(PatternRowId.create(2L), RowNumber.create(2))
            )
        )
        assertEquals(2, pattern.content.rows.size)
    }

    @Test
    fun create_withIndependentIdsAndOrderedRowNumbers_ok() {
        // Порядок проверяется по rowNumber, не по id.
        val pattern = basePattern(
            rows = listOf(
                PatternRow(id = PatternRowId.create(100L), rowNumber = RowNumber.create(1)),
                PatternRow(id = PatternRowId.create(50L), rowNumber = RowNumber.create(2))
            )
        )
        assertEquals(2, pattern.content.rows.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun create_withUnorderedRows_throws() {
        basePattern(
            rows = listOf(
                PatternRow(PatternRowId.create(1L), RowNumber.create(2)),
                PatternRow(PatternRowId.create(2L), RowNumber.create(1))
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun create_withDuplicateRows_throws() {
        basePattern(
            rows = listOf(
                PatternRow(PatternRowId.create(1L), RowNumber.create(1)),
                PatternRow(PatternRowId.create(2L), RowNumber.create(1))
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun create_withZeroScale_throws() {
        Pattern(
            id = PatternId.create(1L),
            name = PatternName.create("Тест"),
            reading = PatternReading(
                technique = Technique.KNITTING,
                direction = PatternDirection.LTR,
                isReversible = false
            ),
            background = PatternBackground(
                scale = 0f
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun create_withNaNScale_throws() {
        Pattern(
            id = PatternId.create(1L),
            name = PatternName.create("Тест"),
            reading = PatternReading(
                technique = Technique.KNITTING,
                direction = PatternDirection.LTR,
                isReversible = false
            ),
            background = PatternBackground(
                scale = Float.NaN
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun create_withInfiniteScale_throws() {
        Pattern(
            id = PatternId.create(1L),
            name = PatternName.create("Тест"),
            reading = PatternReading(
                technique = Technique.KNITTING,
                direction = PatternDirection.LTR,
                isReversible = false
            ),
            background = PatternBackground(
                scale = Float.POSITIVE_INFINITY
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun create_withInfiniteOffsetX_throws() {
        Pattern(
            id = PatternId.create(1L),
            name = PatternName.create("Тест"),
            reading = PatternReading(
                technique = Technique.KNITTING,
                direction = PatternDirection.LTR,
                isReversible = false
            ),
            background = PatternBackground(
                offsetX = Float.NEGATIVE_INFINITY
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun create_withNaNOffsetY_throws() {
        Pattern(
            id = PatternId.create(1L),
            name = PatternName.create("Тест"),
            reading = PatternReading(
                technique = Technique.KNITTING,
                direction = PatternDirection.LTR,
                isReversible = false
            ),
            background = PatternBackground(
                offsetY = Float.NaN
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun create_withNaNOffsetX_throws() {
        Pattern(
            id = PatternId.create(1L),
            name = PatternName.create("Тест"),
            reading = PatternReading(
                technique = Technique.KNITTING,
                direction = PatternDirection.LTR,
                isReversible = false
            ),
            background = PatternBackground(
                offsetX = Float.NaN
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun create_withPositiveInfiniteOffsetX_throws() {
        Pattern(
            id = PatternId.create(1L),
            name = PatternName.create("Тест"),
            reading = PatternReading(
                technique = Technique.KNITTING,
                direction = PatternDirection.LTR,
                isReversible = false
            ),
            background = PatternBackground(
                offsetX = Float.POSITIVE_INFINITY
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun create_withInfiniteOffsetYPositive_throws() {
        Pattern(
            id = PatternId.create(1L),
            name = PatternName.create("Тест"),
            reading = PatternReading(
                technique = Technique.KNITTING,
                direction = PatternDirection.LTR,
                isReversible = false
            ),
            background = PatternBackground(
                offsetY = Float.POSITIVE_INFINITY
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun create_withDuplicateRowId_throws() {
        basePattern(
            rows = listOf(
                PatternRow(PatternRowId.create(1L), RowNumber.create(1)),
                PatternRow(PatternRowId.create(1L), RowNumber.create(2))
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun create_withDuplicateRepeatCode_throws() {
        basePattern(
            repeats = listOf(
                PatternRepeat("A", StitchCount.create(10), RowCount.create(1)),
                PatternRepeat("A", StitchCount.create(20), RowCount.create(2))
            )
        )
    }

    @Test
    fun findRowById_returnsRow_whenPresent() {
        val row1 = PatternRow(id = PatternRowId.create(10L), rowNumber = RowNumber.create(1))
        val row2 = PatternRow(id = PatternRowId.create(11L), rowNumber = RowNumber.create(2))
        val pattern = Pattern(
            id = PatternId.create(1L),
            name = PatternName.create("Схема"),
            reading = PatternReading(
                technique = Technique.KNITTING,
                direction = PatternDirection.LTR,
                isReversible = false
            ),
            content = PatternContent(
                rows = listOf(row1, row2)
            )
        )
        assertEquals(row2, pattern.content.findRowById(PatternRowId.create(11L)))
    }

    @Test
    fun findRowById_returnsNull_whenAbsent() {
        val pattern = Pattern(
            id = PatternId.create(1L),
            name = PatternName.create("Схема"),
            reading = PatternReading(
                technique = Technique.KNITTING,
                direction = PatternDirection.LTR,
                isReversible = false
            )
        )
        assertNull(pattern.content.findRowById(PatternRowId.create(99L)))
    }

    @Test
    fun findSymbolByCode_returnsSymbol_whenPresent() {
        val symbol = Symbol(
            code = "K",
            displayName = "Лицевая",
            textGlyph = "V",
            category = SymbolCategory.STANDARD,
            defaultColumnSpan = Span.ONE
        )
        val pattern = Pattern(
            id = PatternId.create(1L),
            name = PatternName.create("Схема"),
            reading = PatternReading(
                technique = Technique.KNITTING,
                direction = PatternDirection.LTR,
                isReversible = false
            ),
            content = PatternContent(
                legend = setOf(symbol)
            )
        )
        assertEquals(symbol, pattern.content.findSymbolByCode("K"))
    }

    @Test
    fun findSymbolByCode_returnsNull_whenAbsent() {
        val pattern = Pattern(
            id = PatternId.create(1L),
            name = PatternName.create("Схема"),
            reading = PatternReading(
                technique = Technique.KNITTING,
                direction = PatternDirection.LTR,
                isReversible = false
            )
        )
        assertNull(pattern.content.findSymbolByCode("X"))
    }
}
