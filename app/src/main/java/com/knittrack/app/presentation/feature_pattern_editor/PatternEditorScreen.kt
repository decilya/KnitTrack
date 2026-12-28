package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knittrack.app.R
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.model.ChartLayout
import com.knittrack.app.presentation.common.EmptyStateAction
import com.knittrack.app.presentation.common.EmptyStateView
import com.knittrack.app.presentation.common.LoadingView
import com.knittrack.app.presentation.feature_pattern_editor.PatternEditorContract.Intent

/** Редактор схемы: список схем, а у открытой — вся схема на холсте и её правка. */
@Composable
fun PatternEditorScreen(
    viewModel: PatternEditorViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var isCreating by rememberSaveable { mutableStateOf(false) }
    var pendingCell by remember { mutableStateOf<PendingCell?>(null) }
    PatternEditorEffects(viewModel.effect)

    Scaffold(
        topBar = {
            PatternEditorTopBar(state, viewModel::onIntent, onBack = onNavigateBack, onCreate = { isCreating = true })
        }
    ) { padding ->
        PatternEditorContent(
            state = state,
            onIntent = viewModel::onIntent,
            onCreate = { isCreating = true },
            onCellTap = { rowId, column -> pendingCell = PendingCell(rowId, column) },
            modifier = Modifier.padding(padding)
        )
    }

    if (isCreating) {
        CreatePatternDialog(
            onDismiss = { isCreating = false },
            onCreate = { params ->
                viewModel.onIntent(Intent.CreatePattern(params))
                isCreating = false
            }
        )
    }
    if (state.ui.showEditTutorial) EditTutorialDialog { viewModel.onIntent(Intent.DismissEditTutorial) }
    state.data.pattern?.let { pattern -> EditingWindows(pattern, state.ui, viewModel::onIntent) }
    val cell = pendingCell
    val legend = state.data.pattern?.content?.legend
    if (cell != null && legend != null) {
        SymbolPickerBottomSheet(
            legend = legend,
            onSymbolSelected = { code ->
                viewModel.onIntent(Intent.SelectSymbol(code))
                viewModel.onIntent(Intent.AddOperation(cell.rowId, cell.column))
                pendingCell = null
            },
            onDismiss = { pendingCell = null }
        )
    }
}

/** Загрузка, ошибка, список схем или открытая схема. */
@Composable
private fun PatternEditorContent(
    state: PatternEditorContract.State,
    onIntent: (Intent) -> Unit,
    onCreate: () -> Unit,
    onCellTap: (PatternRowId, ColumnStart) -> Unit,
    modifier: Modifier
) {
    val pattern = state.data.pattern
    when {
        state.data.isLoading && pattern == null -> LoadingView(modifier)
        state.data.errorRes != null && pattern == null -> EmptyStateView(
            icon = Icons.Default.Warning,
            title = stringResource(R.string.pattern_editor_load_error),
            description = stringResource(R.string.pattern_editor_load_error_hint),
            action = EmptyStateAction(stringResource(R.string.error_retry)) { onIntent(Intent.Retry) },
            modifier = modifier.fillMaxSize()
        )
        pattern == null -> PatternCatalog(
            patterns = state.data.availablePatterns,
            onSelect = { onIntent(Intent.SelectPattern(it)) },
            onCreate = onCreate,
            onDelete = { onIntent(Intent.DeletePattern(it)) },
            modifier = modifier
        )
        pattern.content.rows.isEmpty() -> EmptyStateView(
            icon = Icons.Default.GridOn,
            title = stringResource(R.string.pattern_editor_no_rows),
            description = stringResource(R.string.pattern_editor_no_rows_hint),
            action = EmptyStateAction(stringResource(R.string.pattern_editor_add_row)) { onIntent(Intent.AddRow) },
            modifier = modifier.fillMaxSize()
        )
        else -> PatternEditorBody(
            pattern = pattern,
            state = state,
            callbacks = PatternEditorCallbacks(
                onIntent = onIntent,
                onCellTap = onCellTap,
                onCellLongPress = { rowId, column -> pattern.content.editingOf(rowId, column)?.let(onIntent) }
            ),
            modifier = modifier
        )
    }
}

/** Что править в клетке: петлю, которая её занимает, а в пустой — её ряд. */
private fun PatternContent.editingOf(rowId: PatternRowId, column: ColumnStart): Intent? {
    val row = findRowById(rowId) ?: return null
    val operation = ChartLayout(this).operationAt(indexOf(row), column.value)
    return if (operation == null) Intent.EditRow(row) else Intent.EditOperation(operation)
}

/** Окна правки операции, ряда и легенды. */
@Composable
private fun EditingWindows(pattern: Pattern, ui: PatternEditorContract.UiState, onIntent: (Intent) -> Unit) {
    val dismiss = { onIntent(Intent.DismissEditor) }
    ui.editingOperation?.let { operation ->
        EditOperationDialog(
            operation = operation,
            legend = pattern.content.legend,
            onDismiss = dismiss,
            onUpdate = { code, columnSpan, rowSpan, color ->
                onIntent(Intent.UpdateOperation(operation, code, columnSpan, color, rowSpan))
            },
            onDelete = { onIntent(Intent.DeleteOperationFromDialog(operation)) }
        )
    }
    ui.editingRow?.let { row ->
        RowEditorSheet(
            row = row,
            onDismiss = dismiss,
            onMove = { number -> onIntent(Intent.UpdateRowNumber(row.id, number)) },
            onDelete = { onIntent(Intent.DeleteRow(row.id)) }
        )
    }
    if (ui.isLegendEditorOpen) {
        LegendEditorSheet(
            pattern = pattern,
            showAddButton = ui.showLegendAddButton,
            callbacks = LegendEditorCallbacks(
                onAddSymbol = { name, glyph, span -> onIntent(Intent.AddSymbol(name, glyph, span)) },
                onDeleteSymbol = { code -> onIntent(Intent.DeleteSymbol(code)) },
                onDismiss = { onIntent(Intent.CloseLegendEditor) }
            )
        )
    }
}

/** Подсказка, как править схему; показывается один раз и из меню. */
@Composable
private fun EditTutorialDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pattern_editor_tutorial_title)) },
        text = { Text(stringResource(R.string.pattern_editor_tutorial_message)) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.pattern_editor_ok)) }
        }
    )
}
