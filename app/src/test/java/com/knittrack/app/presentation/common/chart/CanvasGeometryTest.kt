package com.knittrack.app.presentation.common.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.model.ChartArea
import com.knittrack.app.domain.model.ChartLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Перевод точки касания в клетку схемы. */
class CanvasGeometryTest {

    private val rows = (1..3).map { PatternRow(PatternRowId.create(it.toLong()), RowNumber.create(it)) }
    private val geometry = CanvasGeometry(
        cell = 10f,
        header = 20f,
        layout = ChartLayout(PatternContent(rows = rows)),
        columns = 5
    )

    private fun cellAt(x: Float, y: Float) = geometry.cellAt(Offset(x, y))

    /** Точка внутри сетки даёт индекс ряда и колонки; первый ряд внизу. */
    @Test
    fun pointInsideGrid() {
        assertEquals(CanvasCell(rowIndex = 1, column = 2), cellAt(x = 45f, y = 15f))
        assertEquals(CanvasCell(rowIndex = 0, column = 0), cellAt(x = 20f, y = 29f))
    }

    /** Заголовок с номерами рядов и область за сеткой клетками не являются. */
    @Test
    fun pointsOutsideGrid() {
        assertNull(cellAt(x = 19f, y = 5f))
        assertNull(cellAt(x = 25f, y = -1f))
        assertNull(cellAt(x = 70f, y = 5f))
        assertNull(cellAt(x = 25f, y = 30f))
    }

    /** Рисуются клетки, которые видны хотя бы краем: широкая петля с одной видимой клеткой не пропадает. */
    @Test
    fun partlyVisibleStitchIsDrawn() {
        val visible = geometry.cellsIn(Rect(left = 45f, top = 5f, right = 61f, bottom = 20f))

        assertEquals(ChartArea(column = 2, top = 0, columns = 3, rows = 2), visible)
        assertTrue(ChartArea(column = 0, top = 1, columns = 3, rows = 1).overlaps(visible))
        assertFalse(ChartArea(column = 0, top = 1, columns = 2, rows = 1).overlaps(visible))
        assertFalse(ChartArea(column = 2, top = 2, columns = 1, rows = 1).overlaps(visible))
    }
}
