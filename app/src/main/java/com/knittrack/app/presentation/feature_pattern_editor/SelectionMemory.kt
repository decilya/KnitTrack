package com.knittrack.app.presentation.feature_pattern_editor

import androidx.lifecycle.SavedStateHandle
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.presentation.feature_pattern_editor.PatternEditorContract.SelectionState

private const val KEY_ROW_ID = "selectedRowId"
private const val KEY_COLUMN = "selectedColumn"
private const val KEY_SYMBOL = "selectedSymbolCode"
private const val KEY_IS_STICKY_MODE = "isStickyMode"

/** Помнит выделение на схеме, когда система выгружает приложение. */
internal class SelectionMemory(private val savedState: SavedStateHandle) {

    /** Последнее запомненное выделение. */
    fun restore() = SelectionState(
        selectedRowId = savedState.get<Long>(KEY_ROW_ID)?.let(PatternRowId::createOrNull),
        selectedColumn = savedState.get<Int>(KEY_COLUMN)?.let(ColumnStart::createOrNull),
        selectedSymbolCode = savedState[KEY_SYMBOL],
        isStickyMode = savedState[KEY_IS_STICKY_MODE] ?: true
    )

    /** Запоминает [selection]. */
    fun save(selection: SelectionState) {
        savedState[KEY_ROW_ID] = selection.selectedRowId?.value
        savedState[KEY_COLUMN] = selection.selectedColumn?.value
        savedState[KEY_SYMBOL] = selection.selectedSymbolCode
        savedState[KEY_IS_STICKY_MODE] = selection.isStickyMode
    }
}
