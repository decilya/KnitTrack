package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.presentation.common.chart.CanvasPainter
import com.knittrack.app.presentation.common.chart.ChartAnchor
import com.knittrack.app.presentation.common.chart.ChartCanvas
import com.knittrack.app.presentation.common.chart.ChartViewport
import com.knittrack.app.presentation.common.chart.drawGrid
import com.knittrack.app.presentation.common.chart.drawOperations
import com.knittrack.app.presentation.common.chart.drawRowNumbers
import com.knittrack.app.presentation.common.chart.rememberCanvasPainter
import com.knittrack.app.presentation.feature_pattern_editor.PatternEditorContract.Intent
import com.knittrack.app.presentation.feature_pattern_editor.PatternEditorContract.State

/** Схема для правки: нажатие ставит петлю, долгое нажатие открывает её правку. */
@Composable
internal fun PatternCanvas(
    pattern: Pattern,
    state: State,
    callbacks: PatternEditorCallbacks,
    modifier: Modifier = Modifier
) {
    var scale by rememberSaveable(pattern.id.value) { mutableFloatStateOf(1f) }
    var pan by rememberSaveable(pattern.id.value, stateSaver = offsetSaver) { mutableStateOf(Offset.Zero) }
    val painter = rememberCanvasPainter(pattern, columns = editableColumnsOf(pattern))

    BoxWithConstraints(modifier) {
        val window = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val viewport = {
            ChartViewport(painter.geometry.size, window, scale, anchor = ChartAnchor.FIRST_STITCH).pannedTo(pan)
        }
        val target = { tap: Offset ->
            painter.geometry.cellAt(viewport().contentAt(tap))?.let { cell ->
                CellTarget(pattern.content.rows[cell.rowIndex].id, ColumnStart.create(cell.column))
            }
        }
        ChartCanvas(
            viewport = viewport,
            onViewportChange = {
                scale = it.scale
                pan = it.pan
            },
            modifier = Modifier.fillMaxSize().cellGestures(
                onLongPress = { tap -> target(tap)?.let { callbacks.onCellLongPress(it.rowId, it.column) } },
                onTap = { tap -> target(tap)?.let { callbacks.dispatchTap(it, state.selection) } }
            )
        ) {
            drawGrid(painter)
            drawRowNumbers(painter, pattern)
            drawOperations(painter)
            drawSelection(painter, pattern, state.selection)
        }
    }
}

/** Нажатия по клеткам; действия берутся последние, поэтому жест не прерывается после каждой правки. */
@Composable
private fun Modifier.cellGestures(onLongPress: (Offset) -> Unit, onTap: (Offset) -> Unit): Modifier {
    val currentLongPress by rememberUpdatedState(onLongPress)
    val currentTap by rememberUpdatedState(onTap)
    return pointerInput(Unit) {
        detectTapGestures(onLongPress = { currentLongPress(it) }, onTap = { currentTap(it) })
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

private const val MIN_COLUMNS = 10

/** Столько свободных столбцов хватает самому широкому встроенному символу. */
private const val SPARE_COLUMNS = 6

/** Шире этого сетка не растёт. */
private const val MAX_COLUMNS = 500

/** Столбцы холста: справа всегда есть куда добавить петлю, пока схема не достигла предела. */
internal fun editableColumnsOf(pattern: Pattern): Int {
    val used = pattern.content.columnCount
    return maxOf(used, (used + SPARE_COLUMNS).coerceIn(MIN_COLUMNS, MAX_COLUMNS))
}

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
