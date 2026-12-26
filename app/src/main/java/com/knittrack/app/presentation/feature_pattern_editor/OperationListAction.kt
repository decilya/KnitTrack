package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.presentation.common.symbolLabel

/**
 * Кнопка toolbar и список рядов с операциями. Доступная замена долгому тапу
 * по холсту: открывает те же редакторы ряда и операции.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OperationListAction(
    content: PatternContent,
    onIntent: (PatternEditorContract.Intent) -> Unit
) {
    var isOpen by remember { mutableStateOf(false) }
    IconButton(onClick = { isOpen = true }) {
        Icon(
            Icons.AutoMirrored.Filled.List,
            contentDescription = stringResource(R.string.pattern_editor_operations_open)
        )
    }
    if (isOpen) {
        ModalBottomSheet(onDismissRequest = { isOpen = false }) {
            OperationList(content) { intent ->
                isOpen = false
                onIntent(intent)
            }
        }
    }
}

/** Ряды схемы и операции под каждым из них. */
@Composable
private fun OperationList(content: PatternContent, onSelect: (PatternEditorContract.Intent) -> Unit) {
    LazyColumn(Modifier.fillMaxWidth()) {
        content.rows.forEach { row ->
            item(key = "row-${row.id.value}") {
                Text(
                    text = stringResource(R.string.pattern_editor_row_prefix, row.rowNumber.value),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(PatternEditorContract.Intent.EditRow(row)) }
                        .padding(16.dp)
                )
            }
            row.operations.forEach { operation ->
                item(key = "operation-${row.id.value}-${operation.columnStart.value}") {
                    Text(
                        text = stringResource(
                            R.string.pattern_editor_operations_item,
                            operation.columnStart.value + 1,
                            "${operation.symbol.textGlyph} ${symbolLabel(operation.symbol)}"
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(PatternEditorContract.Intent.EditOperation(operation)) }
                            .padding(horizontal = 32.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}
