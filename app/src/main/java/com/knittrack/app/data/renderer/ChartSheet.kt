package com.knittrack.app.data.renderer

import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternOperation

private const val CELL_SIZE = 32
private const val PADDING = 50

/** Прямоугольник операции на листе, в пикселях. */
internal data class OperationBox(val x: Int, val y: Int, val width: Int, val height: Int)

/** Разметка листа экспорта, общая для SVG и PDF. */
internal class ChartSheet(private val content: PatternContent) {

    val width: Int = PADDING + content.columnCount * CELL_SIZE
    val height: Int = PADDING + content.rowExtent * CELL_SIZE

    /** Обходит операции сверху вниз с их местом на листе. */
    fun forEachOperation(draw: (PatternOperation, OperationBox) -> Unit) {
        content.rows.forEachIndexed { rowIndex, row ->
            row.operations.forEach { draw(it, it.box(rowIndex)) }
        }
    }

    private fun PatternOperation.box(rowIndex: Int) = OperationBox(
        x = PADDING + columnStart.value * CELL_SIZE,
        y = PADDING + rowIndex * CELL_SIZE,
        width = effectiveColumnSpan.value * CELL_SIZE,
        height = effectiveRowSpan.value * CELL_SIZE
    )
}
