package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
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
import androidx.compose.ui.res.stringResource
import com.knittrack.app.R

/** Меню «Ещё» редактора: экспорт, легенда и повтор туториала. */
@Composable
internal fun EditorOverflowMenu(
    onExportSvg: () -> Unit,
    onExportPdf: () -> Unit,
    onIntent: (PatternEditorContract.Intent) -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { isExpanded = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.pattern_editor_more))
        }
        DropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }) {
            listOf(
                R.string.export_svg to onExportSvg,
                R.string.export_pdf to onExportPdf,
                R.string.pattern_editor_legend_open to { onIntent(PatternEditorContract.Intent.OpenLegendEditor) },
                R.string.pattern_editor_tutorial_open to { onIntent(PatternEditorContract.Intent.ShowEditTutorial) }
            ).forEach { (label, action) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    onClick = {
                        isExpanded = false
                        action()
                    }
                )
            }
        }
    }
}
