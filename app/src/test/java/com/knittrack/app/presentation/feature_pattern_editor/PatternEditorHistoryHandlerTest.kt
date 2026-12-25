package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.model.AddPatternOperationParams
import com.knittrack.app.domain.service.DeleteOperationParams
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Отмена и повтор операций редактора без ViewModel и Compose. */
class PatternEditorHistoryHandlerTest : PatternEditorViewModelTestBase() {

    private val handler = PatternEditorHistoryHandler(
        PatternEditorOperationUseCases(addPatternOperationUseCase, mockk(), deleteOperationUseCase)
    )

    private fun data(history: OperationHistory) = PatternEditorContract.DataState(
        currentPatternId = PatternId.create(1L), pattern = pattern(), history = history
    )

    /** Новая операция очищает стек повтора. */
    @Test
    fun recordDropsRedoStack() {
        val history = OperationHistory(undone = listOf(operation(1))).record(operation(0))

        assertEquals(OperationHistory(done = listOf(operation(0))), history)
    }

    /** Отмена удаляет последнюю операцию и переносит её в стек повтора. */
    @Test
    fun undoDeletesOperationAndMovesItToRedo() = runTest {
        coEvery { deleteOperationUseCase(any()) } returns Result.Success(Unit)
        val history = OperationHistory(done = listOf(operation(0)))

        val step = (handler.undo(data(history))?.invoke() as Result.Success).data

        coVerify { deleteOperationUseCase(DeleteOperationParams(operation(0).patternRowId, operation(0).columnStart)) }
        assertEquals(OperationHistory(undone = listOf(operation(0))), step.update(history))
    }

    /** Повтор добавляет отменённую операцию с теми же параметрами. */
    @Test
    fun redoAddsUndoneOperationBack() = runTest {
        val params = slot<AddPatternOperationParams>()
        coEvery { addPatternOperationUseCase(capture(params)) } returns Result.Success(operation(2))
        val history = OperationHistory(undone = listOf(operation(2)))

        val step = (handler.redo(data(history))?.invoke() as Result.Success).data

        assertEquals(operation(2).columnStart, params.captured.columnStart)
        assertEquals(operation(2).symbol, params.captured.symbol)
        assertEquals(OperationHistory(done = listOf(operation(2))), step.update(history))
    }

    /** Без истории отменять и повторять нечего. */
    @Test
    fun emptyHistoryGivesNoActions() {
        assertNull(handler.undo(data(OperationHistory())))
        assertNull(handler.redo(data(OperationHistory())))
    }
}
