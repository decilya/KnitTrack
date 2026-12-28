package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.presentation.feature_pattern_editor.EditorChange.OperationAdded
import com.knittrack.app.presentation.feature_pattern_editor.EditorChange.RowMoved
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.model.AddPatternOperationParams
import com.knittrack.app.domain.service.DeleteOperationParams
import com.knittrack.app.domain.service.UpdatePatternRowNumberParams
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Отмена и повтор операций редактора без ViewModel и Compose. */
class EditHistoryCommandsTest : PatternEditorViewModelTestBase() {

    private val editor = EditHistoryCommands(
        PatternEditorOperationUseCases(addPatternOperationUseCase, mockk(), deleteOperationUseCase),
        PatternEditorRowUseCases(mockk(), updatePatternRowNumberUseCase, mockk())
    )

    private fun data(history: EditHistory) = PatternEditorContract.DataState(
        currentPatternId = PatternId.create(1L), pattern = pattern(), history = history
    )

    /** Новая операция очищает стек повтора. */
    @Test
    fun recordDropsRedoStack() {
        val history = EditHistory(undone = listOf(OperationAdded(operation(1)))).record(OperationAdded(operation(0)))

        assertEquals(EditHistory(done = listOf(OperationAdded(operation(0)))), history)
    }

    /** Отмена удаляет последнюю операцию и переносит её в стек повтора. */
    @Test
    fun undoDeletesOperationAndMovesItToRedo() = runTest {
        coEvery { deleteOperationUseCase(any()) } returns Result.Success(Unit)
        val history = EditHistory(done = listOf(OperationAdded(operation(0))))

        val step = (editor.undo(data(history))?.invoke() as Result.Success).data

        coVerify { deleteOperationUseCase(DeleteOperationParams(operation(0).patternRowId, operation(0).columnStart)) }
        assertEquals(EditHistory(undone = listOf(OperationAdded(operation(0)))), step.update(history))
    }

    /** Повтор добавляет отменённую операцию с теми же параметрами. */
    @Test
    fun redoAddsUndoneOperationBack() = runTest {
        val params = slot<AddPatternOperationParams>()
        coEvery { addPatternOperationUseCase(capture(params)) } returns Result.Success(operation(2))
        val history = EditHistory(undone = listOf(OperationAdded(operation(2))))

        val step = (editor.redo(data(history))?.invoke() as Result.Success).data

        assertEquals(operation(2).columnStart, params.captured.columnStart)
        assertEquals(operation(2).symbol, params.captured.symbol)
        assertEquals(EditHistory(done = listOf(OperationAdded(operation(2)))), step.update(history))
    }

    /** Перенос ряда отменяется обратным переносом и повторяется прямым. */
    @Test
    fun rowMoveIsUndoneAndRedone() = runTest {
        val moves = mutableListOf<UpdatePatternRowNumberParams>()
        coEvery { updatePatternRowNumberUseCase(capture(moves)) } returns Result.Success(Unit)
        val moved = RowMoved(row().id, from = RowNumber.create(1), to = RowNumber.create(3))
        val history = EditHistory(done = listOf(moved))

        val undone = (editor.undo(data(history))?.invoke() as Result.Success).data.update(history)
        val redone = (editor.redo(data(undone))?.invoke() as Result.Success).data.update(undone)

        assertEquals(listOf(1, 3), moves.map { it.newRowNumber.value })
        assertEquals(EditHistory(undone = listOf(moved)), undone)
        assertEquals(history, redone)
    }

    /** Без истории отменять и повторять нечего. */
    @Test
    fun emptyHistoryGivesNoActions() {
        assertNull(editor.undo(data(EditHistory())))
        assertNull(editor.redo(data(EditHistory())))
    }
}
