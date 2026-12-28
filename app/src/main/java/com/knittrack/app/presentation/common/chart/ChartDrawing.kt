package com.knittrack.app.presentation.common.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import com.knittrack.app.domain.model.ChartArea
import com.knittrack.app.domain.model.PlacedOperation
import com.knittrack.app.domain.model.isBlackReadableOn

/** Цвета и стили текста холста схемы. */
internal data class CanvasStyle(
    val stitch: Color,
    val grid: Color,
    val highlight: Color,
    val currentRow: Color,
    val rowNumber: TextStyle,
    val glyph: TextStyle
)

/** Всё, что нужно для отрисовки кадра холста. */
internal data class CanvasPainter(
    val geometry: CanvasGeometry,
    val style: CanvasStyle,
    val textMeasurer: TextMeasurer
)

/** Рисует сетку, номера рядов и петли, которые попадают в область [visible]. */
internal fun DrawScope.drawChart(painter: CanvasPainter, visible: Rect) {
    val cells = painter.geometry.cellsIn(visible)
    drawGrid(painter)
    drawRowNumbers(painter, cells)
    // В порядке раскладки: высокие петли поверх соседних.
    painter.geometry.layout.operations.forEach { if (it.area.overlaps(cells)) drawOperation(painter, it) }
}

/** Рисует горизонтальные и вертикальные линии сетки. */
private fun DrawScope.drawGrid(painter: CanvasPainter) {
    val geometry = painter.geometry
    val layout = geometry.layout
    val top = (layout.height - layout.content.rows.size) * geometry.cell
    for (line in 0..layout.content.rows.size) {
        val y = top + line * geometry.cell
        drawLine(painter.style.grid, Offset(0f, y), Offset(geometry.width, y))
    }
    for (column in 0..geometry.columns) {
        val x = geometry.header + column * geometry.cell
        drawLine(painter.style.grid, Offset(x, top), Offset(x, geometry.height))
    }
}

/** Рисует в левой колонке номера рядов, которые видны в [cells]. */
private fun DrawScope.drawRowNumbers(painter: CanvasPainter, cells: ChartArea) {
    val geometry = painter.geometry
    (cells.top until cells.top + cells.rows).mapNotNull(geometry.layout::rowIndexAt).forEach { rowIndex ->
        val row = geometry.layout.content.rows[rowIndex]
        val layout = painter.textMeasurer.measure(row.rowNumber.value.toString(), painter.style.rowNumber)
        val topLeft = Offset(
            x = (geometry.header - layout.size.width) / 2f,
            y = geometry.layout.topOf(rowIndex) * geometry.cell + (geometry.cell - layout.size.height) / 2f
        )
        drawText(textLayoutResult = layout, topLeft = topLeft)
    }
}

private fun DrawScope.drawOperation(painter: CanvasPainter, placed: PlacedOperation) {
    val cell = painter.geometry.cell
    val (operation, area) = placed
    val topLeft = Offset(painter.geometry.header + area.column * cell, area.top * cell)
    val size = Size(area.columns * cell, area.rows * cell)
    val color = colorOrDefault(operation.colorHex, painter.style.stitch)
    drawRect(color = color, topLeft = topLeft, size = size)
    drawRect(color = painter.style.grid, topLeft = topLeft, size = size, style = Stroke())
    val glyph = painter.textMeasurer.measure(operation.symbol.textGlyph, painter.style.glyph)
    val glyphOffset = Offset((size.width - glyph.size.width) / 2f, (size.height - glyph.size.height) / 2f)
    drawText(textLayoutResult = glyph, color = glyphColorOn(color), topLeft = topLeft + glyphOffset)
}

/** Чёрный или белый: что лучше видно на петле цвета [background], в том числе в тёмной теме. */
internal fun glyphColorOn(background: Color): Color =
    if (isBlackReadableOn(background.toArgb())) Color.Black else Color.White

/** Подсвечивает весь ряд: заливка с рамкой видна и на цветных схемах. */
internal fun DrawScope.drawCurrentRow(painter: CanvasPainter, rowIndex: Int) {
    val geometry = painter.geometry
    val topLeft = Offset(0f, geometry.layout.topOf(rowIndex) * geometry.cell)
    val size = Size(geometry.width, geometry.cell)
    drawRect(color = painter.style.currentRow, topLeft = topLeft, size = size, alpha = CURRENT_ROW_FILL)
    drawRect(color = painter.style.currentRow, topLeft = topLeft, size = size, style = Stroke(CURRENT_ROW_BORDER.toPx()))
}

private val CURRENT_ROW_BORDER = 3.dp

/** Заливка слабая, чтобы не гасить символы и цвета петель. */
private const val CURRENT_ROW_FILL = 0.15f
