package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdsClick
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.knittrack.app.R
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.model.PatternSummary
import com.knittrack.app.presentation.common.BackTopBar
import com.knittrack.app.presentation.feature_pattern_editor.PatternEditorContract.Intent

/** Верхняя панель редактора: выбор схемы, отмена и повтор, способ добавления, экспорт. */
@Composable
internal fun PatternEditorTopBar(
    state: PatternEditorContract.State,
    onIntent: (Intent) -> Unit,
    onBack: () -> Unit,
    onCreate: () -> Unit
) {
    val pattern = state.data.pattern
    val svgLauncher = rememberExportLauncher("image/svg+xml") { onIntent(Intent.ExportSvg(it)) }
    val pdfLauncher = rememberExportLauncher("application/pdf") { onIntent(Intent.ExportPdf(it)) }
    BackTopBar(
        onBack = onBack,
        title = {
            PatternSelector(
                current = pattern?.name?.value,
                patterns = state.data.availablePatterns,
                onSelect = { onIntent(Intent.SelectPattern(it)) },
                onCreate = onCreate
            )
        },
        actions = {
            pattern?.let { OperationListAction(it.content, onIntent) }
            HistoryActions(state.data, onIntent)
            ModeAction(state.selection.isStickyMode, onToggle = { onIntent(Intent.ToggleMode) })
            EditorOverflowMenu(
                onExportSvg = { pattern?.let { svgLauncher.launch("pattern_${it.id.value}.svg") } },
                onExportPdf = { pattern?.let { pdfLauncher.launch("pattern_${it.id.value}.pdf") } },
                onIntent = onIntent
            )
        }
    )
}

/** Название открытой схемы; нажатие открывает список схем. */
@Composable
private fun PatternSelector(
    current: String?,
    patterns: List<PatternSummary>,
    onSelect: (PatternId) -> Unit,
    onCreate: () -> Unit
) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        Text(
            text = current ?: stringResource(R.string.pattern_editor_select_pattern),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clickable { isOpen = true }
        )
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            patterns.forEach { pattern ->
                DropdownMenuItem(
                    text = { Text(pattern.name.value) },
                    onClick = {
                        isOpen = false
                        onSelect(pattern.id)
                    }
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.pattern_editor_create_title)) },
                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                onClick = {
                    isOpen = false
                    onCreate()
                }
            )
        }
    }
}

/** Способ добавления: нажатие ставит выбранный символ или спрашивает, какой поставить. */
@Composable
private fun ModeAction(isSticky: Boolean, onToggle: () -> Unit) {
    IconButton(onClick = onToggle) {
        Icon(
            imageVector = if (isSticky) Icons.Default.TouchApp else Icons.Default.AdsClick,
            contentDescription = stringResource(
                if (isSticky) R.string.pattern_editor_mode_sticky else R.string.pattern_editor_mode_sheet
            )
        )
    }
}
