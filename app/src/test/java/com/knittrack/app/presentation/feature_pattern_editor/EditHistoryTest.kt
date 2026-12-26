package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.presentation.feature_pattern_editor.EditorChange.OperationAdded
import com.knittrack.app.presentation.feature_pattern_editor.EditorChange.RowMoved
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import org.junit.Assert.assertEquals
import org.junit.Test

/** Ручные правки не оставляют в истории операций, которых уже нет в схеме. */
class EditHistoryTest : PatternEditorViewModelTestBase() {

    private val history = EditHistory(
        done = listOf(OperationAdded(operation(0)), OperationAdded(operation(1))),
        undone = listOf(OperationAdded(operation(2)))
    )

    /** Отмена после правки относится к новому виду операции. */
    @Test
    fun replaceKeepsUpdatedOperation() {
        val recolored = operation(1).copy(colorHex = "#FF0000")

        assertEquals(EditHistory(done = listOf(OperationAdded(operation(0)), OperationAdded(recolored))), history.replace(recolored))
    }

    /** Удалённую вручную операцию отменить нельзя. */
    @Test
    fun forgetDropsDeletedOperation() {
        assertEquals(EditHistory(done = listOf(OperationAdded(operation(0)))), history.forget(operation(1)))
    }

    /** Вместе с рядом из истории уходят все его операции. */
    @Test
    fun forgetRowDropsItsOperations() {
        assertEquals(EditHistory(), history.forgetRow(row().id))
    }

    /** Удаление ряда меняет номера остальных: прежние переносы отменять уже некуда. */
    @Test
    fun forgetRowDropsMovesOfOtherRows() {
        val moved = RowMoved(PatternRowId.create(99L), from = RowNumber.create(1), to = RowNumber.create(3))

        assertEquals(EditHistory(), EditHistory(done = listOf(moved)).forgetRow(row().id))
    }
}
