package com.knittrack.app.presentation.common.chart

import androidx.compose.ui.geometry.Offset
import com.knittrack.app.domain.model.ChartLayout

/** Текущее преобразование холста: масштаб вокруг начала координат и смещение. */
internal data class CanvasTransform(val scale: Float, val offset: Offset)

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

    /**
     * Преобразование для холста высотой [canvasHeight]: без сдвига первый ряд
     * стоит у нижнего края, поэтому новый ряд сверху не смещает остальные.
     */
    fun anchoredToBottom(canvasHeight: Float, scale: Float, pan: Offset) =
        CanvasTransform(scale, Offset(pan.x, canvasHeight - height * scale + pan.y))

    /** Клетка под точкой [tap] или `null`, если точка вне сетки. */
    fun cellAt(tap: Offset, transform: CanvasTransform): CanvasCell? {
        val local = (tap - transform.offset) / transform.scale
        val inside = local.x >= header && local.y >= 0f &&
            local.x < width && local.y < height
        return if (inside) {
            layout.rowIndexAt((local.y / cell).toInt())
                ?.let { CanvasCell(rowIndex = it, column = ((local.x - header) / cell).toInt()) }
        } else {
            null
        }
    }
}
