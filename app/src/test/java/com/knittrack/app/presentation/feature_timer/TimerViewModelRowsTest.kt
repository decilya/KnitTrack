package com.knittrack.app.presentation.feature_timer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.knittrack.app.R
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.FakeSettingsRepository
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.KnittingProgress
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.ProjectTotals
import com.knittrack.app.domain.entity.RecordMetadata
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.RowRepeat
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.SessionId
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.domain.model.SessionDraft
import com.knittrack.app.domain.service.MoveChartRowParams
import com.knittrack.app.domain.service.SetProjectRowsParams
import com.knittrack.app.domain.service.TimerState
import com.knittrack.app.presentation.feature_timer.TimerContract.Intent
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Один счётчик: «+1» и «−» двигают ряды проекта и ряд схемы вместе. */
@OptIn(ExperimentalCoroutinesApi::class)
class TimerViewModelRowsTest {

    private val session = mockk<TimerSessionCoordinator>(relaxed = true)
    private val progress = mockk<ProjectProgressCoordinator>()
    private val projects = MutableStateFlow<Result<List<Project>>>(Result.Success(listOf(project(chartRow = 2L))))
    private val moves = mutableListOf<MoveChartRowParams>()

    /** Подменяет главный диспетчер и источники экрана. */
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { session.elapsedTime } returns MutableStateFlow(0L)
        every { session.state } returns MutableStateFlow(TimerState.IDLE)
        coEvery { session.restoredDraft() } returns null
        every { progress.projects() } returns projects
        coEvery { progress.chart(any()) } returns Result.Success(chart(rowCount = 3))
        coEvery { progress.moveChart(capture(moves)) } returns Result.Success(Unit)
    }

    /** Возвращает главный диспетчер. */
    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel() = TimerViewModel(
        session, progress, SavedStateHandle(mapOf("projectId" to 1L)),
        mockk { every { getStringRes(any()) } returns R.string.error_database },
        FakeSettingsRepository()
    )

    private fun move(delta: Int, knittedRows: Int) =
        MoveChartRowParams(ProjectId.create(1L), delta, RowCount.create(knittedRows))

    /** Показаны ряды проекта, схема получает тот же сдвиг и новый итог. */
    @Test
    fun counterAndChartMoveTogether() = runTest {
        val viewModel = viewModel()

        listOf(Intent.IncrementRow, Intent.IncrementRow, Intent.DecrementRow).forEach(viewModel::onIntent)

        assertEquals(21, viewModel.state.value.knittedRows)
        assertEquals(listOf(move(1, 21), move(1, 22), move(-1, 21)), moves)
    }

    /** Ниже начала сессии счётчик не идёт, поэтому и схема стоит. */
    @Test
    fun nothingMovesBelowSessionStart() = runTest {
        val viewModel = viewModel()

        viewModel.onIntent(Intent.DecrementRow)

        assertEquals(20, viewModel.state.value.knittedRows)
        assertEquals(emptyList<MoveChartRowParams>(), moves)
    }

    /** Сброс возвращает схему на все ряды сессии. */
    @Test
    fun resetMovesChartBack() = runTest {
        val viewModel = viewModel()
        repeat(2) { viewModel.onIntent(Intent.IncrementRow) }

        viewModel.onIntent(Intent.Reset)

        assertEquals(20, viewModel.state.value.knittedRows)
        assertEquals(move(-2, 20), moves.last())
    }

    /** Схема не сдвинулась — счётчик тоже возвращается, а экран узнаёт об ошибке. */
    @Test
    fun failedMoveRevertsCounter() = runTest {
        coEvery { progress.moveChart(any()) } returns Result.Error(AppError.ValidationError(ErrorCode.INVALID_ARGUMENT))
        val viewModel = viewModel()

        viewModel.onIntent(Intent.IncrementRow)

        assertEquals(20, viewModel.state.value.knittedRows)
    }

    /** Нажатия до восстановления ждут его и продолжают прежнюю сессию, а не начинают новую. */
    @Test
    fun tapsWaitForRestoredSession() = runTest {
        val saved = CompletableDeferred<SessionDraft?>()
        coEvery { session.restoredDraft() } coAnswers { saved.await() }
        val viewModel = viewModel()

        listOf(Intent.Start, Intent.IncrementRow).forEach(viewModel::onIntent)
        verify(exactly = 0) { session.start() }
        coVerify(exactly = 0) { session.saveDraft(any()) }

        saved.complete(SessionDraft(ProjectId.create(1L), RowCount.create(5)))
        verify(exactly = 1) { session.start() }
        assertEquals(6, viewModel.state.value.rowCount)
    }

    /** Схема не вернулась — сессия остаётся целой: иначе счётчик и схема разошлись бы. */
    @Test
    fun failedResetKeepsSession() = runTest {
        val viewModel = viewModel()
        repeat(2) { viewModel.onIntent(Intent.IncrementRow) }
        coEvery { progress.moveChart(any()) } returns Result.Error(AppError.ValidationError(ErrorCode.INVALID_ARGUMENT))

        viewModel.onIntent(Intent.Reset)

        assertEquals(22, viewModel.state.value.knittedRows)
        assertEquals(false, viewModel.state.value.isSaving)
        coVerify(exactly = 0) { session.reset() }
    }

    /** Пока сессия сохраняется, нажатие не сдвигает схему в отрыве от счётчика. */
    @Test
    fun tapWhileSavingIsIgnored() = runTest {
        coEvery { session.saveSession(any()) } coAnswers { awaitCancellation() }
        val viewModel = viewModel()
        viewModel.onIntent(Intent.IncrementRow)
        viewModel.onIntent(Intent.SaveSession)

        listOf(Intent.IncrementRow, Intent.Reset).forEach(viewModel::onIntent)

        assertEquals(1, viewModel.state.value.rowCount)
        assertEquals(1, moves.size)
    }

    /** Текущий ряд схемы берётся из прогресса проекта и меняется вместе с ним. */
    @Test
    fun currentRowFollowsProject() = runTest {
        val viewModel = viewModel()
        assertEquals(2, viewModel.state.value.currentRow?.rowNumber?.value)

        projects.value = Result.Success(listOf(project(chartRow = 3L)))

        assertEquals(3, viewModel.state.value.currentRow?.rowNumber?.value)
        coVerify(exactly = 1) { progress.chart(any()) }
    }

    /** После правки в редакторе схема перечитывается, после отвязки исчезает. */
    @Test
    fun chartIsRefreshedAndDetached() = runTest {
        val viewModel = viewModel()
        coEvery { progress.chart(any()) } returns Result.Success(chart(rowCount = 5))

        viewModel.onIntent(Intent.RefreshChart)
        assertEquals(5, viewModel.state.value.chart?.content?.rows?.size)

        projects.value = Result.Success(listOf(project(chartRow = null, patternId = null)))
        assertNull(viewModel.state.value.chart)
    }

    private fun chart(rowCount: Int) = Pattern(
        id = PatternId.create(PATTERN),
        name = PatternName.create("Рис"),
        reading = PatternReading(Technique.KNITTING, PatternDirection.ALTERNATING, isReversible = false),
        content = PatternContent(
            rows = (1..rowCount).map { PatternRow(PatternRowId.create(it.toLong()), RowNumber.create(it)) }
        )
    )

    private fun project(chartRow: Long?, patternId: Long? = PATTERN) = Project(
        id = ProjectId.create(1L),
        name = ProjectName.create("Шарф"),
        category = Category.KNITTING,
        metadata = RecordMetadata(createdAt = 0L, updatedAt = 0L, syncStatus = SyncStatus.PENDING),
        totals = ProjectTotals(rows = RowCount.create(20)),
        progress = KnittingProgress(
            patternId = patternId?.let(PatternId::create),
            currentPatternRowId = chartRow?.let(PatternRowId::create),
            currentRowNumber = chartRow?.let { RowCount.create(it.toInt()) } ?: RowCount.ZERO
        )
    )

    private companion object {
        const val PATTERN = 9L
    }

    /** Новое число рядов: в сессии остаётся то, что вернула запись; схему сдвигает она же. */
    @Test
    fun settingRowsKeepsRestInSession() = runTest {
        coEvery { progress.setRows(any()) } returns Result.Success(RowCount.ZERO)
        val viewModel = viewModel()
        viewModel.onIntent(Intent.IncrementRow)

        viewModel.onIntent(Intent.SetRows(RowCount.create(15), RowRepeat.create(6)))

        coVerify(exactly = 1) {
            progress.setRows(
                SetProjectRowsParams(ProjectId.create(1L), RowCount.create(15), RowCount.create(1), RowRepeat.create(6))
            )
        }
        assertEquals(0, viewModel.state.value.rowCount)
        assertEquals(false, viewModel.state.value.isSaving)
        assertEquals(listOf(move(1, 21)), moves)
    }

    /** Не записалось — ни счётчик, ни схема не меняются. */
    @Test
    fun failedSettingChangesNothing() = runTest {
        coEvery { progress.setRows(any()) } returns Result.Error(AppError.NotFoundError(ErrorCode.PROJECT_NOT_FOUND))
        val viewModel = viewModel()

        viewModel.onIntent(Intent.SetRows(RowCount.create(15), null))

        assertEquals(20, viewModel.state.value.knittedRows)
        assertEquals(emptyList<MoveChartRowParams>(), moves)
    }

    /** Ушли с экрана во время записи: сохранённая сессия всё равно сбрасывается и не запишется второй раз. */
    @Test
    fun savedSessionIsResetAfterLeaving() = runTest {
        val written = CompletableDeferred<Unit>()
        coEvery { session.saveSession(any()) } coAnswers {
            written.await()
            Result.Success(SessionId.create(1L))
        }
        val viewModel = viewModel()
        viewModel.onIntent(Intent.IncrementRow)
        viewModel.onIntent(Intent.SaveSession)

        viewModel.viewModelScope.cancel()
        written.complete(Unit)

        coVerify(exactly = 1) { session.reset() }
        verify(exactly = 0) { session.start() }
    }

    /** Окно оценки открывается после «Сохранить», когда пришло время. */
    @Test
    fun reviewIsRequestedAfterSaving() = runTest {
        coEvery { session.saveSession(any()) } returns Result.Success(SessionId.create(1L))
        coEvery { session.isTimeForReview() } returns true
        val viewModel = viewModel()
        viewModel.onIntent(Intent.IncrementRow)

        viewModel.onIntent(Intent.SaveSession)

        assertEquals(
            listOf(TimerContract.Effect.SessionSaved, TimerContract.Effect.RequestReview),
            viewModel.effect.take(2).toList()
        )
    }
}
