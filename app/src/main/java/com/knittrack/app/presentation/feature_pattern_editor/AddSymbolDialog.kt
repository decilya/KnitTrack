package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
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
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.presentation.common.NumberField
import java.io.Serializable

/** Свой символ, как его набирают. */
private data class SymbolForm(
    val name: String = "",
    val glyph: String = "",
    val width: String = "1"
) : Serializable {
    /** Ширина в колонках или null, если это не ширина. */
    val span: Span? get() = width.toIntOrNull()?.let(Span::createOrNull)

    /** Все поля заполнены. */
    val isFilled: Boolean get() = name.isNotBlank() && glyph.isNotBlank()
}

/** Диалог своего символа; «ОК» доступна, когда всё заполнено и ширина верна. */
@Composable
internal fun AddSymbolDialog(
    onDismiss: () -> Unit,
    onAdd: (displayName: String, textGlyph: String, span: Span) -> Unit
) {
    var form by rememberSaveable { mutableStateOf(SymbolForm()) }
    val span = form.span
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pattern_editor_legend_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SymbolField(R.string.pattern_editor_legend_name, form.name) { form = form.copy(name = it) }
                SymbolField(R.string.pattern_editor_legend_glyph, form.glyph) { form = form.copy(glyph = it) }
                NumberField(R.string.pattern_editor_legend_span, form.width, isError = span == null) {
                    form = form.copy(width = it)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (span != null) onAdd(form.name, form.glyph, span) },
                enabled = span != null && form.isFilled
            ) { Text(stringResource(R.string.pattern_editor_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.pattern_editor_cancel)) }
        }
    )
}

@Composable
private fun SymbolField(label: Int, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        singleLine = true
    )
}
