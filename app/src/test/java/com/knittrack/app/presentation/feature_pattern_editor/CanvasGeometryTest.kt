package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.ui.geometry.Offset
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.model.ChartLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Перевод точки касания в клетку схемы с учётом масштаба и смещения. */
class CanvasGeometryTest {

    private val rows = (1..3).map { PatternRow(PatternRowId.create(it.toLong()), RowNumber.create(it)) }
    private val geometry = CanvasGeometry(
        cell = 10f,
        header = 20f,
        layout = ChartLayout(PatternContent(rows = rows)),
        columns = 5
    )

    private fun cellAt(x: Float, y: Float, offset: Offset = Offset.Zero, scale: Float = 1f) =
        geometry.cellAt(Offset(x, y), CanvasTransform(scale, offset))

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

    /** Без сдвига низ сетки совпадает с низом холста при любом масштабе. */
    @Test
    fun gridStandsOnCanvasBottom() {
        val transform = geometry.anchoredToBottom(canvasHeight = 100f, scale = 2f, pan = Offset(5f, 0f))

        assertEquals(CanvasTransform(2f, Offset(5f, 40f)), transform)
    }

    /** Смещение и масштаб применяются в обратном порядке отрисовки. */
    @Test
    fun appliesOffsetAndScale() {
        val cell = cellAt(x = 100f + 45f * 2, y = 50f + 15f * 2, offset = Offset(100f, 50f), scale = 2f)

        assertEquals(CanvasCell(rowIndex = 1, column = 2), cell)
    }
}
