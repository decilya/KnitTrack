package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.presentation.common.chart.CanvasPainter
import com.knittrack.app.presentation.common.chart.drawGrid
import com.knittrack.app.presentation.common.chart.drawOperations
import com.knittrack.app.presentation.common.chart.drawRowNumbers
import com.knittrack.app.presentation.common.chart.rememberCanvasPainter
import com.knittrack.app.presentation.feature_pattern_editor.PatternEditorContract.Intent
import com.knittrack.app.presentation.feature_pattern_editor.PatternEditorContract.State

@Composable
internal fun PatternCanvas(
    pattern: Pattern,
    state: State,
    callbacks: PatternEditorCallbacks,
    modifier: Modifier = Modifier
) {
    var scale by rememberSaveable(pattern.id.value) { mutableStateOf(1f) }
    var offset by rememberSaveable(pattern.id.value, stateSaver = offsetSaver) { mutableStateOf(Offset.Zero) }
    val painter = rememberCanvasPainter(pattern, columns = maxColumnsOf(pattern))

    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
                    offset += pan
                }
            }
            .pointerInput(
                pattern,
                painter.geometry,
                state.selection.isStickyMode,
                state.selection.selectedSymbolCode
            ) {
                fun target(tap: Offset): CellTarget? =
                    painter.geometry.cellAt(
                        tap,
                        painter.geometry.anchoredToBottom(size.height.toFloat(), scale, offset)
                    )?.let { cell ->
                        CellTarget(pattern.content.rows[cell.rowIndex].id, ColumnStart.create(cell.column))
                    }
                detectTapGestures(
                    onLongPress = { tap ->
                        target(tap)?.let {
                            callbacks.onCellLongPress(it.rowId, it.column)
                        }
                    },
                    onTap = { tap -> target(tap)?.let { callbacks.dispatchTap(it, state.selection) } }
                )
            }
    ) {
        val origin = painter.geometry.anchoredToBottom(size.height, scale, offset).offset
        translate(left = origin.x, top = origin.y) {
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero) {
                drawGrid(painter)
                drawRowNumbers(painter, pattern)
                drawOperations(painter)
                drawSelection(painter, pattern, state.selection)
            }
        }
    }
}

private data class CellTarget(val rowId: PatternRowId, val column: ColumnStart)

private fun PatternEditorCallbacks.dispatchTap(
    target: CellTarget,
    selection: PatternEditorContract.SelectionState
) {
    onIntent(Intent.SelectRow(target.rowId))
    onIntent(Intent.SelectColumn(target.column))
    when {
        !selection.isStickyMode -> onCellTap(target.rowId, target.column)
        selection.selectedSymbolCode != null -> onIntent(Intent.AddOperation(target.rowId, target.column))
    }
}

private const val MIN_SCALE = 0.5f
private const val MAX_SCALE = 4f
private const val MIN_COLUMNS = 10

/** Колонки холста: справа всегда есть куда добавить петлю. */
internal fun maxColumnsOf(pattern: Pattern): Int = pattern.content.columnCount.coerceAtLeast(MIN_COLUMNS)

private val offsetSaver = listSaver<Offset, Float>(
    save = { listOf(it.x, it.y) },
    restore = { Offset(it[0], it[1]) }
)

/** Подсвечивает выбранную клетку, если выбраны и ряд, и колонка. */
private fun DrawScope.drawSelection(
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
