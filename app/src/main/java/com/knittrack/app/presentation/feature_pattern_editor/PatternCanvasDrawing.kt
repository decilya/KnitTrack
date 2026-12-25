package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternOperation

/** Цвета и стили текста холста схемы. */
internal data class CanvasStyle(
    val stitch: Color,
    val grid: Color,
    val highlight: Color,
    val rowNumber: TextStyle,
    val glyph: TextStyle
)

/** Всё, что нужно для отрисовки кадра холста. */
internal data class CanvasPainter(
    val geometry: CanvasGeometry,
    val style: CanvasStyle,
    val textMeasurer: TextMeasurer
)

/** Рисует горизонтальные и вертикальные линии сетки. */
internal fun DrawScope.drawGrid(painter: CanvasPainter) {
    val geometry = painter.geometry
    val width = geometry.header + geometry.columns * geometry.cell
    val height = geometry.rows * geometry.cell
    for (rowIndex in 0..geometry.rows) {
        val y = rowIndex * geometry.cell
        drawLine(painter.style.grid, Offset(0f, y), Offset(width, y))
    }
    for (column in 0..geometry.columns) {
        val x = geometry.header + column * geometry.cell
        drawLine(painter.style.grid, Offset(x, 0f), Offset(x, height))
    }
}

/** Рисует номера рядов в левой колонке. */
internal fun DrawScope.drawRowNumbers(painter: CanvasPainter, pattern: Pattern) {
    val geometry = painter.geometry
    pattern.content.rows.forEachIndexed { rowIndex, row ->
        val layout = painter.textMeasurer.measure(row.rowNumber.value.toString(), painter.style.rowNumber)
        val topLeft = Offset(
            x = (geometry.header - layout.size.width) / 2f,
            y = rowIndex * geometry.cell + (geometry.cell - layout.size.height) / 2f
        )
        drawText(textLayoutResult = layout, topLeft = topLeft)
    }
}

/** Рисует операции; многорядные — последними, чтобы их не перекрыли соседние ряды. */
internal fun DrawScope.drawOperations(painter: CanvasPainter, pattern: Pattern) {
    pattern.content.rows
        .flatMapIndexed { rowIndex, row -> row.operations.map { rowIndex to it } }
        .sortedBy { (_, operation) -> operation.effectiveRowSpan.value > 1 }
        .forEach { (rowIndex, operation) -> drawOperation(painter, rowIndex, operation) }
}

private fun DrawScope.drawOperation(painter: CanvasPainter, rowIndex: Int, operation: PatternOperation) {
    val cell = painter.geometry.cell
    val topLeft = Offset(painter.geometry.header + operation.columnStart.value * cell, rowIndex * cell)
    val size = Size(operation.effectiveColumnSpan.value * cell, operation.effectiveRowSpan.value * cell)
    drawRect(color = colorOrDefault(operation.colorHex, painter.style.stitch), topLeft = topLeft, size = size)
    val glyph = painter.textMeasurer.measure(operation.symbol.textGlyph, painter.style.glyph)
    val glyphOffset = Offset((size.width - glyph.size.width) / 2f, (size.height - glyph.size.height) / 2f)
    drawText(textLayoutResult = glyph, topLeft = topLeft + glyphOffset)
}

/** Подсвечивает выбранную клетку, если выбраны и ряд, и колонка. */
internal fun DrawScope.drawSelection(
    painter: CanvasPainter,
    pattern: Pattern,
    selection: PatternEditorContract.SelectionState
) {
    val column = selection.selectedColumn ?: return
    val rowIndex = pattern.content.rows.indexOfFirst { it.id == selection.selectedRowId }
    if (rowIndex < 0) return
    val cell = painter.geometry.cell
    drawRect(
        color = painter.style.highlight,
        topLeft = Offset(painter.geometry.header + column.value * cell, rowIndex * cell),
        size = Size(cell, cell)
    )
}
