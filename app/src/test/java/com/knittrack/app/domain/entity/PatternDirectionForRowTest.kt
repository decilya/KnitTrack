package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Test

/** Направление чтения ряда схемы. */
class PatternDirectionForRowTest {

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

    /** LTR: все ряды читаются слева направо. */
    @Test
    fun getDirectionForRow_ltr_returnsLtrForAllRows() {
        val rows = listOf(
            PatternRow(PatternRowId.create(1L), RowNumber.create(1)),
            PatternRow(PatternRowId.create(2L), RowNumber.create(2))
        )
        val pattern = basePattern(rows = rows).withDirection(PatternDirection.LTR)
        assertEquals(PatternDirection.LTR, pattern.getDirectionForRow(rows[0]))
        assertEquals(PatternDirection.LTR, pattern.getDirectionForRow(rows[1]))
    }

    /** RTL: все ряды читаются справа налево. */
    @Test
    fun getDirectionForRow_rtl_returnsRtlForAllRows() {
        val rows = listOf(
            PatternRow(PatternRowId.create(1L), RowNumber.create(1)),
            PatternRow(PatternRowId.create(2L), RowNumber.create(2))
        )
        val pattern = basePattern(rows = rows).withDirection(PatternDirection.RTL)
        assertEquals(PatternDirection.RTL, pattern.getDirectionForRow(rows[0]))
        assertEquals(PatternDirection.RTL, pattern.getDirectionForRow(rows[1]))
    }

    /** ALTERNATING: направление чередуется по индексу ряда. */
    @Test
    fun getDirectionForRow_alternating_returnsAlternating() {
        val rows = listOf(
            PatternRow(PatternRowId.create(1L), RowNumber.create(1)),
            PatternRow(PatternRowId.create(2L), RowNumber.create(2)),
            PatternRow(PatternRowId.create(3L), RowNumber.create(3)),
            PatternRow(PatternRowId.create(4L), RowNumber.create(4))
        )
        val pattern = basePattern(rows = rows).withDirection(PatternDirection.ALTERNATING)
        assertEquals(PatternDirection.RTL, pattern.getDirectionForRow(rows[0])) // index 0
        assertEquals(PatternDirection.LTR, pattern.getDirectionForRow(rows[1])) // index 1
        assertEquals(PatternDirection.RTL, pattern.getDirectionForRow(rows[2])) // index 2
        assertEquals(PatternDirection.LTR, pattern.getDirectionForRow(rows[3])) // index 3
    }

    /** ALTERNATING с одним рядом начинается справа. */
    @Test
    fun getDirectionForRow_alternatingSingleRow_returnsRtl() {
        val rows = listOf(PatternRow(PatternRowId.create(1L), RowNumber.create(1)))
        val pattern = basePattern(rows = rows).withDirection(PatternDirection.ALTERNATING)
        assertEquals(PatternDirection.RTL, pattern.getDirectionForRow(rows[0])) // index 0
    }

    /** Без рядов направление не определено. */
    @Test(expected = IllegalArgumentException::class)
    fun getDirectionForRow_emptyRows_throws() {
        val pattern = basePattern().withDirection(PatternDirection.LTR)
        pattern.getDirectionForRow(PatternRow(PatternRowId.create(1L), RowNumber.create(1)))
    }

    /** Ряд не из схемы — ошибка. */
    @Test(expected = IllegalArgumentException::class)
    fun getDirectionForRow_rowNotInRows_throws() {
        val rows = listOf(PatternRow(PatternRowId.create(1L), RowNumber.create(1)))
        val pattern = basePattern(rows = rows).withDirection(PatternDirection.ALTERNATING)
        pattern.getDirectionForRow(PatternRow(PatternRowId.create(99L), RowNumber.create(99)))
    }

    /** Ряд ищется по идентификатору, а не по ссылке. */
    @Test
    fun getDirectionForRow_rowWithSameIdDifferentObject_returnsDirection() {
        val rows = listOf(
            PatternRow(PatternRowId.create(1L), RowNumber.create(1)),
            PatternRow(PatternRowId.create(2L), RowNumber.create(2))
        )
        val pattern = basePattern(rows = rows).withDirection(PatternDirection.ALTERNATING)
        // row — другой объект, но тот же id (rows[1].id)
        val sameIdRow = PatternRow(PatternRowId.create(2L), RowNumber.create(2))
        assertEquals(PatternDirection.LTR, pattern.getDirectionForRow(sameIdRow))
    }

    /** Та же схема с другим направлением чтения. */
    private fun Pattern.withDirection(direction: PatternDirection): Pattern =
        copy(reading = reading.copy(direction = direction))
}
