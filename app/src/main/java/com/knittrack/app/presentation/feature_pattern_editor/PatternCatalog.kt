package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.presentation.common.DeleteDialog
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.model.PatternSummary

/** Все схемы, готовые и свои: открыть, удалить или создать новую. */
@Composable
internal fun PatternCatalog(
    patterns: List<PatternSummary>,
    onSelect: (PatternId) -> Unit,
    onCreate: () -> Unit,
    onDelete: (PatternId) -> Unit,
    modifier: Modifier = Modifier
) {
    var deleting by remember { mutableStateOf<PatternSummary?>(null) }
    LazyColumn(modifier) {
        item {
            Button(onClick = onCreate, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text(stringResource(R.string.pattern_editor_create))
            }
        }
        items(patterns, key = { it.id.value }) { pattern ->
            ListItem(
                headlineContent = { Text(pattern.name.value) },
                trailingContent = {
                    IconButton(onClick = { deleting = pattern }) {
                        Icon(Icons.Default.Delete, stringResource(R.string.pattern_delete, pattern.name.value))
                    }
                },
                modifier = Modifier.clickable { onSelect(pattern.id) }
            )
            HorizontalDivider()
        }
    }
    deleting?.let { pattern ->
        DeleteDialog(
            title = stringResource(R.string.pattern_delete_title, pattern.name.value),
            text = stringResource(R.string.pattern_delete_text),
            onConfirm = {
                deleting = null
                onDelete(pattern.id)
            },
            onDismiss = { deleting = null }
        )
    }
}
