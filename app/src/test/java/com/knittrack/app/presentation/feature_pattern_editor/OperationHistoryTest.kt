package com.knittrack.app.presentation.feature_pattern_editor

import org.junit.Assert.assertEquals
import org.junit.Test

/** Ручные правки не оставляют в истории операций, которых уже нет в схеме. */
class OperationHistoryTest : PatternEditorViewModelTestBase() {

    private val history = OperationHistory(
        done = listOf(operation(0), operation(1)),
        undone = listOf(operation(2))
    )

    /** Отмена после правки относится к новому виду операции. */
    @Test
    fun replaceKeepsUpdatedOperation() {
        val recolored = operation(1).copy(colorHex = "#FF0000")

        assertEquals(OperationHistory(done = listOf(operation(0), recolored)), history.replace(recolored))
    }

    /** Удалённую вручную операцию отменить нельзя. */
    @Test
    fun forgetDropsDeletedOperation() {
        assertEquals(OperationHistory(done = listOf(operation(0))), history.forget(operation(1)))
    }

    /** Вместе с рядом из истории уходят все его операции. */
    @Test
    fun forgetRowDropsItsOperations() {
        assertEquals(OperationHistory(), history.forgetRow(row().id))
    }
}
