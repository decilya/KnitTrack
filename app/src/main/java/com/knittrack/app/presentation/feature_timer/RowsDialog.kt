package com.knittrack.app.presentation.feature_timer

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
import com.knittrack.app.domain.entity.RowRepeat
import com.knittrack.app.presentation.common.NumberField
import com.knittrack.app.presentation.common.toNumberIn

/** Ввод числа рядов проекта и повтора узора; пустой повтор — не считать. */
@Composable
internal fun RowsDialog(
    knittedRows: Int,
    repeat: RowRepeat?,
    onIntent: (TimerContract.Intent) -> Unit,
    onClose: () -> Unit
) {
    var rowsText by rememberSaveable { mutableStateOf("$knittedRows") }
    var repeatText by rememberSaveable { mutableStateOf(repeat?.rows?.toString().orEmpty()) }
    val rows = rowsText.toNumberIn(0L..MAX_ROWS)
    val repeatRows = repeatText.toNumberIn(0L..RowRepeat.MAX_ROWS)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.rows_set_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(R.string.card_rows, rowsText, isError = rows == null) { rowsText = it }
                NumberField(R.string.repeat_every, repeatText, isError = repeatRows == null) { repeatText = it }
                Text(stringResource(R.string.repeat_hint))
            }
        },
        confirmButton = {
            TextButton(
                enabled = rows != null && repeatRows != null,
                onClick = {
                    if (rows != null && repeatRows != null) {
                        val total = RowCount.create(rows.toInt())
                        onIntent(TimerContract.Intent.SetRows(total, RowRepeat.createOrNull(repeatRows.toInt())))
                        onClose()
                    }
                }
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onClose) { Text(stringResource(R.string.pattern_editor_cancel)) }
        }
    )
}

private const val MAX_ROWS = 100_000L
