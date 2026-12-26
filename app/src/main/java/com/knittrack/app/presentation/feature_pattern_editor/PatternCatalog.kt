package com.knittrack.app.presentation.feature_pattern_editor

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

/** Все схемы, готовые и свои, и кнопка создания новой. */
@Composable
internal fun PatternCatalog(
    patterns: List<PatternSummary>,
    onSelect: (PatternId) -> Unit,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(modifier) {
        item {
            Button(onClick = onCreate, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text(stringResource(R.string.pattern_editor_create))
            }
        }
        items(patterns, key = { it.id.value }) { pattern ->
            ListItem(
                headlineContent = { Text(pattern.name.value) },
                modifier = Modifier.clickable { onSelect(pattern.id) }
            )
            HorizontalDivider()
        }
    }
}
