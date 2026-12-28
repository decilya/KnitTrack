package com.knittrack.app.presentation.common.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.knittrack.app.domain.model.ChartLayout

/** Клетка сетки: индекс ряда в схеме и номер колонки с нуля. */
internal data class CanvasCell(val rowIndex: Int, val column: Int)

/**
 * Геометрия сетки схемы в пикселях.
 *
 * @property cell сторона клетки.
 * @property header ширина колонки с номерами рядов.
 * @property layout раскладка рядов: первый внизу.
 * @property columns количество колонок.
 */
internal data class CanvasGeometry(
    val cell: Float,
    val header: Float,
    val layout: ChartLayout,
    val columns: Int
) {
    /** Ширина сетки вместе с номерами рядов. */
    val width: Float = header + columns * cell

    /** Высота сетки. */
    val height: Float = layout.height * cell

    /** Размер сетки вместе с номерами рядов. */
    val size: Size get() = Size(width, height)

    /** Клетка в точке сетки [point] или `null`, если точка вне сетки. */
    fun cellAt(point: Offset): CanvasCell? {
        val inside = point.x >= header && point.y >= 0f && point.x < width && point.y < height
        return if (inside) {
            layout.rowIndexAt((point.y / cell).toInt())
                ?.let { CanvasCell(rowIndex = it, column = ((point.x - header) / cell).toInt()) }
        } else {
            null
        }
    }
}
