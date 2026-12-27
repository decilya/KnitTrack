package com.knittrack.app.presentation.feature_timer

import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.service.MoveChartRowParams
import com.knittrack.app.domain.service.MoveChartRowUseCase
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Быстрые нажатия и уход с экрана не разводят счётчик и схему. */
@OptIn(ExperimentalCoroutinesApi::class)
class ProjectProgressCoordinatorTest {

    private val firstMove = CompletableDeferred<Unit>()
    private val started = mutableListOf<Int>()
    private val finished = mutableListOf<Int>()
    private val moveChartRow = mockk<MoveChartRowUseCase> {
        coEvery { this@mockk.invoke(any()) } coAnswers {
            val delta = firstArg<MoveChartRowParams>().delta
            started += delta
            firstMove.await()
            finished += delta
            Result.Success(Unit)
        }
    }
    private val coordinator = ProjectProgressCoordinator(mockk(), mockk(), moveChartRow, mockk(), mockk())

    private fun params(delta: Int) = MoveChartRowParams(ProjectId.create(1L), delta, RowCount.create(5))

    /** Второй сдвиг ждёт первого: иначе оба отсчитались бы от одного ряда. */
    @Test
    fun movesAreQueued() = runTest(UnconfinedTestDispatcher()) {
        listOf(1, -1).forEach { delta -> launch { coordinator.moveChart(params(delta)) } }
        assertEquals(listOf(1), started)

        firstMove.complete(Unit)

        assertEquals(listOf(1, -1), finished)
    }

    /** Экран закрыли сразу после нажатия: сдвиг всё равно доходит до базы. */
    @Test
    fun moveSurvivesLeavingScreen() = runTest(UnconfinedTestDispatcher()) {
        val screen = launch { coordinator.moveChart(params(1)) }
        launch { screen.cancelAndJoin() }

        firstMove.complete(Unit)

        assertEquals(listOf(1), finished)
    }
}
