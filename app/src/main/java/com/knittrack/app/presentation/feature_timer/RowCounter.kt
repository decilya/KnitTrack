package com.knittrack.app.presentation.feature_timer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.RepeatPosition
import com.knittrack.app.domain.entity.RowCount

/**
 * Счётчики экрана: ряды проекта, цель и петли текущего ряда схемы.
 *
 * @param state Состояние экрана.
 * @param onIntent Действия пользователя.
 */
@Composable
internal fun RowCounter(state: TimerContract.State, onIntent: (TimerContract.Intent) -> Unit) {
    val count = countAction(state, onIntent)
    var isEditing by rememberSaveable { mutableStateOf(false) }
    if (isEditing) RowsDialog(state.knittedRows, state.repeat, onIntent, onClose = { isEditing = false })
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            IconButton(
                enabled = state.rowCount > 0,
                onClick = { onIntent(TimerContract.Intent.DecrementRow) }
            ) {
                Icon(Icons.Default.Remove, stringResource(R.string.decrease_row_content_description))
            }
            Text(
                text = state.knittedRows.toString(),
                style = MaterialTheme.typography.displayLarge,
                modifier = Modifier.clickable(
                    enabled = state.projectId != null,
                    onClickLabel = stringResource(R.string.rows_set_title),
                    onClick = { isEditing = true }
                )
            )
            LargeFloatingActionButton(onClick = { count(TimerContract.Intent.IncrementRow) }) {
                Text(text = "+1", style = MaterialTheme.typography.headlineMedium)
            }
        }
        RepeatLabel(state.repeatPosition)
        Text(
            text = stringResource(R.string.session_rows_label, state.rowCount),
            style = MaterialTheme.typography.bodyMedium
        )
        state.targetRowCount?.takeIf { it > 0 }?.let { TargetProgress(state.knittedRows, it) }
        if (state.currentPatternRowNumber != null) {
            StitchCounter(
                stitches = state.currentStitch,
                onDecrement = { onIntent(TimerContract.Intent.DecrementStitch) },
                onIncrement = { count(TimerContract.Intent.IncrementStitch) }
            )
        }
    }
}

/** «Ряд 3 из 6, повтор 4»; без повтора — ничего. */
@Composable
internal fun RepeatLabel(position: RepeatPosition?) {
    if (position == null) return
    Text(
        text = stringResource(R.string.repeat_position, position.row, position.rowsInRepeat, position.repeat),
        style = MaterialTheme.typography.titleMedium
    )
}

/** Действие прибавки с откликом, если он включён: короткий, а на последнем ряду повтора — долгий. */
@Composable
internal fun countAction(
    state: TimerContract.State,
    onIntent: (TimerContract.Intent) -> Unit
): (TimerContract.Intent) -> Unit {
    val haptic = LocalHapticFeedback.current
    return { intent ->
        val endsRepeat = intent is TimerContract.Intent.IncrementRow &&
            state.repeat?.at(RowCount.create(state.knittedRows + 1))?.isLastRow == true
        if (state.hapticsEnabled) {
            haptic.performHapticFeedback(
                if (endsRepeat) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
            )
        }
        onIntent(intent)
    }
}

/** Доля цели, которую уже связали. */
@Composable
private fun TargetProgress(knittedRows: Int, target: Int) {
    LinearProgressIndicator(
        progress = { (knittedRows.toFloat() / target).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
    )
    Text(
        text = "$knittedRows / $target",
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 4.dp)
    )
}

/** Петли в текущем ряду схемы. */
@Composable
private fun StitchCounter(stitches: Int, onDecrement: () -> Unit, onIncrement: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        IconButton(onClick = onDecrement) {
            Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.decrease_stitch))
        }
        Text(
            text = stringResource(R.string.stitch_counter_label, stitches),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        IconButton(onClick = onIncrement) {
            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.increase_stitch))
        }
    }
}
