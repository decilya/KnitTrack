package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.knittrack.app.R

/** Кнопки отмены и повтора в toolbar редактора. */
@Composable
internal fun HistoryActions(
    data: PatternEditorContract.DataState,
    onIntent: (PatternEditorContract.Intent) -> Unit
) {
    IconButton(
        onClick = { onIntent(PatternEditorContract.Intent.UndoLastOperation) },
        enabled = data.history.done.isNotEmpty() && !data.isSaving
    ) {
        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringResource(R.string.pattern_editor_undo))
    }
    IconButton(
        onClick = { onIntent(PatternEditorContract.Intent.RedoOperation) },
        enabled = data.history.undone.isNotEmpty() && !data.isSaving
    ) {
        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = stringResource(R.string.pattern_editor_redo))
    }
}
