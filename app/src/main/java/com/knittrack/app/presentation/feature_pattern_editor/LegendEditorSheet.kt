package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import com.knittrack.app.presentation.common.symbolLabel

/**
 * События легенды.
 *
 * @property onAddSymbol Добавить символ; форма уже проверена.
 * @property onDeleteSymbol Удалить свой символ по коду.
 * @property onDismiss Закрыть легенду.
 */
data class LegendEditorCallbacks(
    val onAddSymbol: (code: String, displayName: String, textGlyph: String, span: Span) -> Unit,
    val onDeleteSymbol: (code: String) -> Unit,
    val onDismiss: () -> Unit
)

/**
 * Легенда схемы: системные символы только читаются, свои можно добавить и удалить.
 *
 * Открывается на пол-экрана: схема сверху остаётся видна.
 *
 * @param showAddButton Показывать ли «Добавить символ»: выключается в настройках.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegendEditorSheet(pattern: Pattern, showAddButton: Boolean, callbacks: LegendEditorCallbacks) {
    var isAdding by remember { mutableStateOf(false) }
    if (isAdding) {
        AddSymbolDialog(
            onDismiss = { isAdding = false },
            onAdd = { code, displayName, glyph, span ->
                callbacks.onAddSymbol(code, displayName, glyph, span)
                isAdding = false
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = callbacks.onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.pattern_editor_legend_title), style = MaterialTheme.typography.titleLarge)
            if (showAddButton) {
                Button(
                    onClick = { isAdding = true },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.pattern_editor_legend_add))
                }
            }
            val (own, system) = pattern.content.legend.partition { it.category == SymbolCategory.CUSTOM }
            LazyColumn(Modifier.fillMaxWidth()) {
                symbolSection(R.string.pattern_editor_legend_system, system, onDelete = null)
                symbolSection(R.string.pattern_editor_legend_custom, own, callbacks.onDeleteSymbol)
            }
        }
    }
}

/** Заголовок и символы раздела; пустой раздел не показывается. [onDelete] равен null, если удалять нельзя. */
private fun LazyListScope.symbolSection(title: Int, symbols: List<Symbol>, onDelete: ((String) -> Unit)?) {
    if (symbols.isEmpty()) return
    item(key = title) {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(vertical = 8.dp)
        )
    }
    items(symbols, key = { it.code }) { symbol -> SymbolRow(symbol, onDelete) }
}

/** Глиф, название и, у своего символа, кнопка удаления. */
@Composable
private fun SymbolRow(symbol: Symbol, onDelete: ((String) -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("${symbol.textGlyph}  ${symbolLabel(symbol)}")
        if (onDelete != null) {
            IconButton(onClick = { onDelete(symbol.code) }) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.pattern_editor_legend_delete))
            }
        }
    }
}
