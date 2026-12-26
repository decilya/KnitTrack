package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.presentation.feature_pattern_editor.PatternEditorContract.Intent

/**
 * Тело экрана Pattern Editor.
 *
 * Содержит вертикальный стек из трёх элементов:
 * 1. Лента рядов ([PatternRowStrip]): выбор и перенос.
 * 2. Canvas с паттерном (PatternCanvas).
 * 3. Сетка символов (LazyVerticalGrid) в режиме sticky (если легенда не пуста).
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
            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp).padding(8.dp)
            ) {
                items(pattern.content.legend.toList(), key = { it.code }) { symbol ->
                    FilterChip(
                        selected = symbol.code == state.selection.selectedSymbolCode,
                        onClick = { callbacks.onIntent(Intent.SelectSymbol(symbol.code)) },
                        label = { Text(symbol.textGlyph) }
                    )
                }
            }
        }
    }
}
