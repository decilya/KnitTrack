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
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.presentation.common.DurationFields
import com.knittrack.app.presentation.common.DurationForm

/** Таймер шёл очень долго: перед сохранением предлагает поправить время [measured]. */
@Composable
internal fun ForgottenTimerDialog(measured: Duration, onIntent: (TimerContract.Intent) -> Unit) {
    var form by rememberSaveable(measured) { mutableStateOf(DurationForm.of(measured)) }
    val duration = form.toDuration(measured)
    AlertDialog(
        onDismissRequest = { onIntent(TimerContract.Intent.PostponeSaving) },
        title = { Text(stringResource(R.string.forgotten_timer_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.forgotten_timer_text))
                DurationFields(form, isError = duration == null) { form = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = duration != null,
                onClick = { duration?.let { onIntent(TimerContract.Intent.ConfirmTime(it)) } }
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = { onIntent(TimerContract.Intent.PostponeSaving) }) {
                Text(stringResource(R.string.pattern_editor_cancel))
            }
        }
    )
}
