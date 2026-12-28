package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.presentation.common.DeleteDialog
import com.knittrack.app.presentation.common.NumberField
import com.knittrack.app.presentation.common.SymbolChips
import java.io.Serializable

private val HEX_PATTERN = Regex("^#[0-9A-Fa-f]{6}$")

/** Правка операции, как её набирают; пустая ширина или высота — как у символа, пустой цвет — без цвета. */
private data class OperationForm(
    val symbolCode: String,
    val columnSpan: String,
    val rowSpan: String,
    val colorHex: String
) : Serializable {
    val isColorValid: Boolean get() = colorHex.isBlank() || HEX_PATTERN.matches(colorHex)
    val isColumnSpanValid: Boolean get() = isSpanValid(columnSpan)
    val isRowSpanValid: Boolean get() = isSpanValid(rowSpan)
    val isValid: Boolean get() = isColorValid && isColumnSpanValid && isRowSpanValid

    private fun isSpanValid(text: String): Boolean = text.isBlank() || text.toSpan() != null
}

private fun String.toSpan(): Span? = toIntOrNull()?.let(Span::createOrNull)

private fun PatternOperation.toForm() = OperationForm(
    symbolCode = symbol.code,
    columnSpan = columnSpanOverride?.value?.toString().orEmpty(),
    rowSpan = rowSpanOverride?.value?.toString().orEmpty(),
    colorHex = colorHex.orEmpty()
)

/** Правка операции: символ, размер, цвет; удаление спрашивает подтверждение. */
@Composable
fun EditOperationDialog(
    operation: PatternOperation,
    legend: Set<Symbol>,
    onDismiss: () -> Unit,
    onUpdate: (symbolCode: String, newColumnSpan: Span?, newRowSpan: Span?, newColorHex: String?) -> Unit,
    onDelete: () -> Unit
) {
    var form by rememberSaveable { mutableStateOf(operation.toForm()) }
    var isDeleting by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pattern_editor_edit_operation_title)) },
        text = { OperationFields(form, legend) { form = it } },
        confirmButton = {
            TextButton(
                onClick = {
                    onUpdate(form.symbolCode, form.columnSpan.toSpan(), form.rowSpan.toSpan(), form.colorHex.ifBlank { null })
                },
                enabled = form.isValid
            ) { Text(stringResource(R.string.pattern_editor_ok)) }
        },
        dismissButton = {
            TextButton(onClick = { isDeleting = true }) {
                Text(stringResource(R.string.pattern_editor_edit_operation_delete))
            }
        }
    )
    if (isDeleting) {
        DeleteDialog(
            title = stringResource(R.string.pattern_editor_edit_operation_delete_confirm),
            text = null,
            onConfirm = {
                isDeleting = false
                onDelete()
            },
            onDismiss = { isDeleting = false }
        )
    }
}

@Composable
private fun OperationFields(form: OperationForm, legend: Set<Symbol>, onChange: (OperationForm) -> Unit) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(stringResource(R.string.pattern_editor_edit_operation_symbol))
        SymbolChips(legend, form.symbolCode, maxHeight = 150.dp) { onChange(form.copy(symbolCode = it)) }
        NumberField(
            R.string.pattern_editor_edit_operation_span, form.columnSpan, !form.isColumnSpanValid, Modifier.fillMaxWidth()
        ) { onChange(form.copy(columnSpan = it)) }
        NumberField(
            R.string.pattern_editor_edit_operation_row_span, form.rowSpan, !form.isRowSpanValid, Modifier.fillMaxWidth()
        ) { onChange(form.copy(rowSpan = it)) }
        Text(stringResource(R.string.pattern_editor_edit_operation_color))
        PresetColors(form.colorHex) { onChange(form.copy(colorHex = it)) }
        OutlinedTextField(
            value = form.colorHex,
            onValueChange = { onChange(form.copy(colorHex = it)) },
            label = { Text(stringResource(R.string.pattern_editor_edit_operation_color_hex)) },
            isError = !form.isColorValid,
            supportingText = if (form.isColorValid) {
                null
            } else {
                { Text(stringResource(R.string.pattern_editor_edit_operation_color_invalid)) }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
