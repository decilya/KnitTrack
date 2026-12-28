package com.knittrack.app.domain.model

import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Раскладка схемы: первый ряд внизу, высокие символы растут вверх. */
class ChartLayoutTest {

    private val symbol = Symbol(code = "K", displayName = "Лицевая", textGlyph = "V", category = SymbolCategory.STANDARD)

    private fun row(number: Int, vararg spans: Pair<Int, Int>) = PatternRow(
        id = PatternRowId.create(number.toLong()),
        rowNumber = RowNumber.create(number),
        operations = spans.map { (column, height) ->
            PatternOperation(
                patternRowId = PatternRowId.create(number.toLong()),
                columnStart = ColumnStart.create(column),
                symbol = symbol,
                rowSpanOverride = Span.create(height)
            )
        }
    )

    private fun layout(vararg rows: PatternRow) = ChartLayout(PatternContent(rows = rows.toList()))

    /** Первый ряд стоит на нижней строке, последний — на верхней. */
    @Test
    fun firstRowIsAtBottom() {
        val layout = layout(row(1), row(2), row(3))

        assertEquals(listOf(2, 1, 0), (0..2).map(layout::topOf))
        assertEquals(listOf(2, 1, 0), (0..2).map(layout::rowIndexAt))
    }

    /** Высокий символ занимает свой ряд и ряды над ним. */
    @Test
    fun tallSymbolGrowsUpwards() {
        val placed = layout(row(1, 0 to 2), row(2), row(3)).operations().single()

        assertEquals(ChartArea(column = 0, top = 1, columns = 1, rows = 2), placed.area)
    }

    /** Символ выше последнего ряда помещается на сетку, но рядов там нет. */
    @Test
    fun spaceAboveLastRowHasNoRow() {
        val layout = layout(row(1), row(2, 0 to 3))

        assertEquals(4, layout.height)
        assertEquals(0, layout.operations().single().area.top)
        assertNull(layout.rowIndexAt(1))
        assertEquals(1, layout.rowIndexAt(2))
    }

    /** Петля находится по любой своей клетке, а в пустой клетке петли нет. */
    @Test
    fun stitchIsFoundInAnyOfItsCells() {
        val layout = layout(row(1, 0 to 2), row(2, 1 to 1))
        val tall = layout.content.rows.first().operations.single()

        assertEquals(listOf(tall, tall), listOf(0, 1).map { layout.operationAt(rowIndex = it, column = 0) })
        assertNull(layout.operationAt(rowIndex = 0, column = 1))
    }

    /** Высокие символы рисуются поверх соседних рядов. */
    @Test
    fun tallSymbolsAreDrawnLast() {
        val order = layout(row(1, 0 to 2), row(2, 1 to 1)).operations().map { it.area.rows }

        assertEquals(listOf(1, 2), order)
    }
}
