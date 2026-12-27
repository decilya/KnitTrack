package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.presentation.common.SymbolChips
import com.knittrack.app.presentation.feature_pattern_editor.PatternEditorContract.Intent

/**
 * Тело экрана Pattern Editor.
 *
 * Содержит вертикальный стек из трёх элементов:
 * 1. Лента рядов ([PatternRowStrip]): выбор и перенос.
 * 2. Canvas с паттерном (PatternCanvas).
 * 3. Сетка символов ([SymbolChips]) в режиме sticky (если легенда не пуста).
 *
 * @param pattern Схема для отображения.
 * @param state Состояние экрана (выбранный ряд, символ, режим sticky).
 * @param callbacks Колбэки для передачи событий в ViewModel.
 * @param modifier Модификатор для внешнего позиционирования (например, weight).
 */
@Composable
internal fun PatternEditorBody(
    pattern: Pattern,
    state: PatternEditorContract.State,
    callbacks: PatternEditorCallbacks,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxSize()) {
        PatternRowStrip(
            rows = pattern.content.rows,
            selectedRowId = state.selection.selectedRowId,
            isBusy = state.data.isSaving || state.data.isLoading,
            onIntent = callbacks.onIntent
        )
        PatternCanvas(
            pattern = pattern,
            state = state,
            callbacks = callbacks,
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
        if (state.selection.isStickyMode && pattern.content.legend.isNotEmpty()) {
            SymbolChips(
                symbols = pattern.content.legend,
                selectedCode = state.selection.selectedSymbolCode,
                maxHeight = 200.dp,
                onSelect = { callbacks.onIntent(Intent.SelectSymbol(it)) }
            )
        }
    }
}
