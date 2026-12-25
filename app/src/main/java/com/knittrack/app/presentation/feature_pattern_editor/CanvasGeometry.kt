package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.ui.geometry.Offset

/** Текущее преобразование холста: масштаб вокруг начала координат и смещение. */
internal data class CanvasTransform(val scale: Float, val offset: Offset)

/** Клетка сетки: индекс ряда (сверху вниз) и номер колонки с нуля. */
internal data class CanvasCell(val rowIndex: Int, val column: Int)

/**
 * Геометрия сетки схемы в пикселях.
 *
 * @property cell сторона клетки.
 * @property header ширина колонки с номерами рядов.
 * @property rows количество рядов.
 * @property columns количество колонок.
 */
internal data class CanvasGeometry(
    val cell: Float,
    val header: Float,
    val rows: Int,
    val columns: Int
) {
    /** Клетка под точкой [tap] или `null`, если точка вне сетки. */
    fun cellAt(tap: Offset, transform: CanvasTransform): CanvasCell? {
        val local = (tap - transform.offset) / transform.scale
        val inside = local.x >= header && local.y >= 0f &&
            local.x < header + columns * cell && local.y < rows * cell
        return if (inside) {
            CanvasCell(rowIndex = (local.y / cell).toInt(), column = ((local.x - header) / cell).toInt())
        } else {
            null
        }
    }
}
