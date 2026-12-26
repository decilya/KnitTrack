package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.model.PlacedOperation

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
    val layout = geometry.layout
    val top = (layout.height - layout.content.rows.size) * geometry.cell
    for (line in 0..layout.content.rows.size) {
        val y = top + line * geometry.cell
        drawLine(painter.style.grid, Offset(0f, y), Offset(width, y))
    }
    for (column in 0..geometry.columns) {
        val x = geometry.header + column * geometry.cell
        drawLine(painter.style.grid, Offset(x, top), Offset(x, geometry.height))
    }
}

/** Рисует номера рядов в левой колонке. */
internal fun DrawScope.drawRowNumbers(painter: CanvasPainter, pattern: Pattern) {
    val geometry = painter.geometry
    pattern.content.rows.forEachIndexed { rowIndex, row ->
        val layout = painter.textMeasurer.measure(row.rowNumber.value.toString(), painter.style.rowNumber)
        val topLeft = Offset(
            x = (geometry.header - layout.size.width) / 2f,
            y = geometry.layout.topOf(rowIndex) * geometry.cell + (geometry.cell - layout.size.height) / 2f
        )
        drawText(textLayoutResult = layout, topLeft = topLeft)
    }
}

/** Рисует петли в порядке раскладки. */
internal fun DrawScope.drawOperations(painter: CanvasPainter) {
    painter.geometry.layout.operations().forEach { drawOperation(painter, it) }
}

private fun DrawScope.drawOperation(painter: CanvasPainter, placed: PlacedOperation) {
    val cell = painter.geometry.cell
    val (operation, area) = placed
    val topLeft = Offset(painter.geometry.header + area.column * cell, area.top * cell)
    val size = Size(area.columns * cell, area.rows * cell)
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
        topLeft = Offset(painter.geometry.header + column.value * cell, painter.geometry.layout.topOf(rowIndex) * cell),
        size = Size(cell, cell)
    )
}
