package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.presentation.feature_pattern_editor.PatternEditorContract.Intent
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * Лента рядов: тап выбирает ряд, протяжка за ручку переносит. Кнопка «Добавить ряд» не уезжает с лентой.
 *
 * Порядок во время протяжки живёт только здесь; в схему уходит один перенос,
 * когда ряд отпущен. Если перенос не сохранился, лента возвращается к [rows].
 *
 * @param rows Ряды в порядке номеров.
 * @param selectedRowId Выбранный ряд.
 * @param isBusy Идёт сохранение или перечитывание схемы: переносить и добавлять пока нельзя.
 */
@Composable
internal fun PatternRowStrip(
    rows: List<PatternRow>,
    selectedRowId: PatternRowId?,
    isBusy: Boolean,
    onIntent: (Intent) -> Unit
) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        RowChips(rows, selectedRowId, isBusy, onIntent, Modifier.weight(1f))
        IconButton(onClick = { onIntent(Intent.AddRow) }, enabled = !isBusy) {
            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.pattern_editor_add_row))
        }
    }
}

@Composable
private fun RowChips(
    rows: List<PatternRow>,
    selectedRowId: PatternRowId?,
    isBusy: Boolean,
    onIntent: (Intent) -> Unit,
    modifier: Modifier
) {
    var order by remember { mutableStateOf(rows) }
    LaunchedEffect(rows, isBusy) { if (!isBusy) order = rows }
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        order = order.toMutableList().apply { add(to.index, removeAt(from.index)) }
    }
    val moveTo = { row: PatternRow, index: Int ->
        rows.getOrNull(index)?.takeIf { it.id != row.id }
            ?.let { onIntent(Intent.UpdateRowNumber(row.id, it.rowNumber)) }
    }

    LazyRow(state = listState, modifier = modifier) {
        itemsIndexed(order, key = { _, row -> row.id.value }) { index, row ->
            ReorderableItem(reorderState, key = row.id.value) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = row.id == selectedRowId,
                        onClick = { onIntent(Intent.SelectRow(row.id)) },
                        label = { Text(stringResource(R.string.pattern_editor_row_prefix, row.rowNumber.value)) },
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    val moveActions = rowMoveActions(index, order.lastIndex) { moveTo(row, it) }
                    Icon(
                        imageVector = Icons.Default.DragHandle,
                        contentDescription = stringResource(R.string.pattern_editor_move_row, row.rowNumber.value),
                        modifier = Modifier
                            .draggableHandle(
                                enabled = !isBusy,
                                onDragStopped = { moveTo(row, order.indexOfFirst { it.id == row.id }) }
                            )
                            .semantics { customActions = moveActions }
                            .padding(end = 4.dp)
                    )
                }
            }
        }
    }
}

/** Действия TalkBack: перенести ряд на одну позицию раньше или позже, если там есть ряд. */
@Composable
private fun rowMoveActions(index: Int, lastIndex: Int, moveTo: (Int) -> Unit): List<CustomAccessibilityAction> {
    val up = stringResource(R.string.pattern_editor_move_row_up)
    val down = stringResource(R.string.pattern_editor_move_row_down)
    return listOf(up to index - 1, down to index + 1)
        .filter { (_, target) -> target in 0..lastIndex }
        .map { (label, target) ->
            CustomAccessibilityAction(label) {
                moveTo(target)
                true
            }
        }
}
