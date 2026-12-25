package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Перевод точки касания в клетку схемы с учётом масштаба и смещения. */
class CanvasGeometryTest {

    private val geometry = CanvasGeometry(cell = 10f, header = 20f, rows = 3, columns = 5)

    private fun cellAt(x: Float, y: Float, offset: Offset = Offset.Zero, scale: Float = 1f) =
        geometry.cellAt(Offset(x, y), CanvasTransform(scale, offset))

    /** Точка внутри сетки даёт индекс ряда и колонки. */
    @Test
    fun pointInsideGrid() {
        assertEquals(CanvasCell(rowIndex = 1, column = 2), cellAt(x = 45f, y = 15f))
    }

    /** Заголовок с номерами рядов и область за сеткой клетками не являются. */
    @Test
    fun pointsOutsideGrid() {
        assertNull(cellAt(x = 19f, y = 5f))
        assertNull(cellAt(x = 25f, y = -1f))
        assertNull(cellAt(x = 70f, y = 5f))
        assertNull(cellAt(x = 25f, y = 30f))
    }

    /** Смещение и масштаб применяются в обратном порядке отрисовки. */
    @Test
    fun appliesOffsetAndScale() {
        val cell = cellAt(x = 100f + 45f * 2, y = 50f + 15f * 2, offset = Offset(100f, 50f), scale = 2f)

        assertEquals(CanvasCell(rowIndex = 1, column = 2), cell)
    }
}
