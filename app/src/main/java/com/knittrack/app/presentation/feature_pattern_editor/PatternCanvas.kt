package com.knittrack.app.presentation.feature_pattern_editor

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternRowId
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
    val painter = rememberCanvasPainter(pattern)
    val haptic = LocalHapticFeedback.current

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
                    painter.geometry.cellAt(tap, CanvasTransform(scale, offset))?.let { cell ->
                        CellTarget(pattern.content.rows[cell.rowIndex].id, ColumnStart.create(cell.column))
                    }
                detectTapGestures(
                    onLongPress = { tap ->
                        target(tap)?.let {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            callbacks.onCellLongPress(it.rowId, it.column)
                        }
                    },
                    onTap = { tap -> target(tap)?.let { callbacks.dispatchTap(it, state.selection) } }
                )
            }
    ) {
        translate(left = offset.x, top = offset.y) {
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero) {
                drawGrid(painter)
                drawRowNumbers(painter, pattern)
                drawOperations(painter, pattern)
                drawSelection(painter, pattern, state.selection)
            }
        }
    }
}

@Composable
private fun rememberCanvasPainter(pattern: Pattern): CanvasPainter {
    val density = LocalDensity.current
    val geometry = with(density) {
        CanvasGeometry(CELL_SIZE.toPx(), HEADER_WIDTH.toPx(), pattern.content.rows.size, maxColumnsOf(pattern))
    }
    val style = CanvasStyle(
        stitch = MaterialTheme.colorScheme.primary,
        grid = MaterialTheme.colorScheme.outline,
        highlight = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
        rowNumber = TextStyle(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant),
        glyph = TextStyle(fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
    )
    return CanvasPainter(geometry, style, rememberTextMeasurer())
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

private val CELL_SIZE = 32.dp
private val HEADER_WIDTH = 40.dp
private const val MIN_SCALE = 0.5f
private const val MAX_SCALE = 4f

internal fun maxColumnsOf(pattern: Pattern): Int {
    val occupied = pattern.content.rows.maxOfOrNull { row ->
        row.operations.maxOfOrNull { operation ->
            operation.columnStart.value + operation.effectiveColumnSpan.value
        } ?: 0
    } ?: 0
    return occupied.coerceAtLeast(10)
}

internal fun colorOrDefault(hex: String?, fallback: Color): Color =
    hex?.let { value ->
        try {
            Color(AndroidColor.parseColor(value))
        } catch (e: IllegalArgumentException) {
            fallback
        }
    } ?: fallback

private val offsetSaver = listSaver<Offset, Float>(
    save = { listOf(it.x, it.y) },
    restore = { Offset(it[0], it[1]) }
)
