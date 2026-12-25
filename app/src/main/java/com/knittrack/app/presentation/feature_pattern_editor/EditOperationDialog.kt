package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.entity.Symbol

/**
 * Диалог редактирования операции (7f-D-6, P3 UX Color Picker 05.11.2026).
 *
 * Позволяет сменить символ, цвет (сетка + HEX), span, удалить операцию.
 * Сетка предустановленных цветов для быстрого выбора.
 * HEX-поле — для точного ввода.
 */
@Composable
fun EditOperationDialog(
    operation: PatternOperation,
    legend: Set<Symbol>,
    onDismiss: () -> Unit,
    onUpdate: (symbolCode: String, newColumnSpan: Span?, newRowSpan: Span?, newColorHex: String?) -> Unit,
    onDelete: () -> Unit
) {
    var selectedSymbolCode by remember { mutableStateOf(operation.symbol.code) }
    var columnSpanText by remember { mutableStateOf(operation.columnSpanOverride?.value?.toString() ?: "") }
    var rowSpanText by remember { mutableStateOf(operation.rowSpanOverride?.value?.toString() ?: "") }
    var colorHex by remember { mutableStateOf(operation.colorHex ?: "") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val isHexValid = colorHex.isBlank() || HEX_PATTERN.matches(colorHex)
    val isColumnSpanValid = isSpanInputValid(columnSpanText)
    val isRowSpanValid = isSpanInputValid(rowSpanText)

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.pattern_editor_edit_operation_delete_confirm)) },
            confirmButton = {
                TextButton(onClick = { showDeleteConfirm = false; onDelete() }) {
                    Text(stringResource(R.string.pattern_editor_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.pattern_editor_cancel))
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pattern_editor_edit_operation_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.pattern_editor_edit_operation_symbol))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp).padding(vertical = 8.dp)
                ) {
                    items(legend.toList(), key = { it.code }) { symbol ->
                        FilterChip(
                            selected = symbol.code == selectedSymbolCode,
                            onClick = { selectedSymbolCode = symbol.code },
                            label = { Text(symbol.textGlyph) }
                        )
                    }
                }

                OutlinedTextField(
                    value = columnSpanText,
                    onValueChange = { columnSpanText = it },
                    isError = !isColumnSpanValid,
                    label = { Text(stringResource(R.string.pattern_editor_edit_operation_span)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )

                OutlinedTextField(
                    value = rowSpanText,
                    onValueChange = { rowSpanText = it },
                    isError = !isRowSpanValid,
                    label = { Text(stringResource(R.string.pattern_editor_edit_operation_row_span)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )

                Text(
                    text = stringResource(R.string.pattern_editor_edit_operation_color),
                    modifier = Modifier.padding(top = 8.dp)
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(6),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 100.dp).padding(vertical = 4.dp)
                ) {
                    items(PRESET_COLORS, key = { it }) { presetHex ->
                        val isSelected = colorHex.equals(presetHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .padding(4.dp)
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(parseColorOrDefault(presetHex))
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = presetHex }
                        )
                    }
                }

                OutlinedTextField(
                    value = colorHex,
                    onValueChange = { colorHex = it },
                    label = { Text(stringResource(R.string.pattern_editor_edit_operation_color_hex)) },
                    isError = !isHexValid,
                    supportingText = if (!isHexValid) {
                        { Text(stringResource(R.string.pattern_editor_edit_operation_color_invalid)) }
                    } else null,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val columnSpan = columnSpanText.toIntOrNull()?.let { Span.createOrNull(it) }
                    val rowSpan = rowSpanText.toIntOrNull()?.let { Span.createOrNull(it) }
                    onUpdate(selectedSymbolCode, columnSpan, rowSpan, colorHex.ifBlank { null })
                },
                enabled = isHexValid && isColumnSpanValid && isRowSpanValid
            ) {
                Text(stringResource(R.string.pattern_editor_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = { showDeleteConfirm = true }) {
                Text(stringResource(R.string.pattern_editor_edit_operation_delete))
            }
        }
    )
}

/** Пустая строка — «без переопределения»; иначе требуется допустимый [Span]. */
private fun isSpanInputValid(text: String): Boolean =
    text.isBlank() || text.toIntOrNull()?.let { Span.createOrNull(it) } != null

private val HEX_PATTERN = Regex("^#[0-9A-Fa-f]{6}$")

private val PRESET_COLORS = listOf(
    "#FF0000",
    "#FF8C00",
    "#FFD700",
    "#00FF00",
    "#00CED1",
    "#1E90FF",
    "#8A2BE2",
    "#FF69B4",
    "#8B4513",
    "#000000",
    "#808080",
    "#FFFFFF"
)

private fun parseColorOrDefault(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (e: IllegalArgumentException) {
    Color.Gray
}
