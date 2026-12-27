package com.knittrack.app.presentation.common

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.model.PatternSummary

/**
 * Выбор схемы из списка; первая строка — «без схемы».
 *
 * @param selected Выбранная сейчас схема или null.
 * @param onSelect Выбор пользователя; null — без схемы.
 */
@Composable
internal fun PatternPickerDialog(
    patterns: List<PatternSummary>,
    selected: PatternId?,
    onSelect: (PatternId?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pattern_choose)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 400.dp)) {
                item { RadioRow(stringResource(R.string.pattern_none), selected == null) { onSelect(null) } }
                items(patterns, key = { it.id.value }) { pattern ->
                    RadioRow(pattern.name.value, pattern.id == selected) { onSelect(pattern.id) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.pattern_editor_cancel)) }
        }
    )
}
