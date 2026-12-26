package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.PatternRowId
import io.mockk.coEvery
import io.mockk.coVerify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Контракт ViewModel для повтора отменённой операции. */
@OptIn(ExperimentalCoroutinesApi::class)
class PatternEditorViewModelRedoTest : PatternEditorViewModelTestBase() {

    /** RedoOperation после отмены заново добавляет операцию и перечитывает схему. */
    @Test
    fun redoAfterUndoRestoresOperation() = runTest {
        coEvery { addPatternOperationUseCase(any()) } returns Result.Success(operation(0))
        coEvery { deleteOperationUseCase(any()) } returns Result.Success(Unit)
        val vm = loadedVm()
        advanceUntilIdle()
        vm.onIntent(PatternEditorContract.Intent.SelectSymbol("K"))
        vm.onIntent(PatternEditorContract.Intent.AddOperation(PatternRowId.create(10L), ColumnStart.create(0)))
        advanceUntilIdle()
        vm.onIntent(PatternEditorContract.Intent.UndoLastOperation)
        advanceUntilIdle()

        vm.onIntent(PatternEditorContract.Intent.RedoOperation)
        advanceUntilIdle()

        assertEquals(EditHistory(done = listOf(EditorChange.OperationAdded(operation(0)))), vm.state.value.data.history)
        coVerify(exactly = 2) { addPatternOperationUseCase(any()) }
    }
}
