package com.knittrack.app.presentation.feature_stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.presentation.common.DeleteDialog
import com.knittrack.app.presentation.common.DurationFields
import com.knittrack.app.presentation.common.DurationForm
import com.knittrack.app.presentation.common.NumberField
import com.knittrack.app.presentation.common.toNumberIn

/** Правка времени и рядов сохранённой сессии; удаление переспрашивает. */
@Composable
internal fun SessionEditor(session: Session, onAction: (StatsContract.Action) -> Unit) {
    var time by rememberSaveable(session) { mutableStateOf(DurationForm.of(session.durationSeconds)) }
    var rowsText by rememberSaveable(session) { mutableStateOf("${session.rowCount.value}") }
    var isDeleting by rememberSaveable(session) { mutableStateOf(false) }
    val duration = time.toDuration(session.durationSeconds)
    val rows = rowsText.toNumberIn(0L..MAX_ROWS)?.let { RowCount.create(it.toInt()) }

    if (isDeleting) {
        DeleteDialog(
            title = stringResource(R.string.session_delete_title),
            text = stringResource(R.string.session_delete_text),
            onConfirm = { onAction(StatsContract.Action.Delete(session)) },
            onDismiss = { isDeleting = false }
        )
        return
    }
    AlertDialog(
        onDismissRequest = { onAction(StatsContract.Action.Edit(null)) },
        title = { Text(stringResource(R.string.session_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DurationFields(time, isError = duration == null) { time = it }
                NumberField(R.string.card_rows, rowsText, isError = rows == null) { rowsText = it }
                TextButton(onClick = { isDeleting = true }) { Text(stringResource(R.string.session_delete)) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = duration != null && rows != null,
                onClick = {
                    if (duration != null && rows != null) {
                        onAction(StatsContract.Action.Correct(session, duration, rows))
                    }
                }
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = { onAction(StatsContract.Action.Edit(null)) }) {
                Text(stringResource(R.string.pattern_editor_cancel))
            }
        }
    )
}

private const val MAX_ROWS = 100_000L
