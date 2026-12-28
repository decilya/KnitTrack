package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.domain.service.CreatePatternParams
import com.knittrack.app.presentation.common.RadioRow
import com.knittrack.app.presentation.common.SymbolChips
import com.knittrack.app.presentation.common.labelRes

/** Ячейка, для которой выбирают символ. */
internal data class PendingCell(
    val rowId: PatternRowId,
    val column: ColumnStart
)

/** Выбор символа для ячейки, на которую нажали; в onSymbolSelected приходит код символа. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SymbolPickerBottomSheet(
    legend: Set<Symbol>,
    onSymbolSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        if (legend.isEmpty()) {
            Text(stringResource(R.string.pattern_editor_no_symbols), Modifier.padding(16.dp))
        } else {
            SymbolChips(legend, selectedCode = null, maxHeight = 300.dp, onSelect = onSymbolSelected)
        }
    }
}

/**
 * Диалог создания новой схемы.
 *
 * Позволяет ввести имя, количество рядов, выбрать технику и направление.
 *
 * @param onDismiss Колбэк отмены (закрытие диалога).
 * @param onCreate Колбэк подтверждения с валидными [CreatePatternParams].
 */
@Composable
internal fun CreatePatternDialog(
    onDismiss: () -> Unit,
    onCreate: (CreatePatternParams) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var rowCountText by rememberSaveable { mutableStateOf("1") }
    var technique by rememberSaveable { mutableStateOf(Technique.KNITTING) }
    var direction by rememberSaveable { mutableStateOf(PatternDirection.ALTERNATING) }
    var error by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pattern_editor_create_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.pattern_editor_name)) }
                )
                Text(stringResource(R.string.pattern_editor_row_count))
                OutlinedTextField(
                    value = rowCountText,
                    onValueChange = { rowCountText = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Technique.entries.forEach { option ->
                    RadioRow(stringResource(option.labelRes), selected = technique == option) { technique = option }
                }
                PatternDirection.entries.forEach { option ->
                    RadioRow(stringResource(option.labelRes), selected = direction == option) { direction = option }
                }
                if (error) Text(stringResource(R.string.pattern_editor_create_error, PatternContent.MAX_ROWS))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val params = parseCreateInput(name, rowCountText, technique, direction)
                if (params == null) error = true else onCreate(params)
            }) { Text(stringResource(R.string.pattern_editor_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.pattern_editor_cancel)) }
        }
    )
}

private fun parseCreateInput(
    name: String,
    rowCountText: String,
    technique: Technique,
    direction: PatternDirection
): CreatePatternParams? {
    val patternName = PatternName.createOrNull(name.trim())
    val rowCount = rowCountText.toIntOrNull()?.takeIf { it in 1..PatternContent.MAX_ROWS }?.let { RowCount.createOrNull(it) }
    return if (patternName != null && rowCount != null) {
        CreatePatternParams(patternName, technique, direction, rowCount)
    } else {
        null
    }
}
