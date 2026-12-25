package com.knittrack.app.presentation.feature_timer

import com.knittrack.app.domain.entity.KnittingProgress
import com.knittrack.app.domain.entity.RecordMetadata
import com.knittrack.app.domain.entity.StitchCount
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.core.common.SyncStatus
import androidx.lifecycle.SavedStateHandle
import com.knittrack.app.R
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.SessionId
import com.knittrack.app.domain.service.SaveSessionParams
import com.knittrack.app.domain.service.TimerState
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Смена проекта на таймере не должна переносить или терять накопленную сессию. */
@OptIn(ExperimentalCoroutinesApi::class)
class TimerViewModelProjectSwitchTest {

    private val session = mockk<TimerSessionCoordinator>(relaxed = true)
    private val progress = mockk<ProjectProgressCoordinator>()
    private val elapsed = MutableStateFlow(0L)
    private val status = MutableStateFlow(TimerState.IDLE)

    /** Подменяет главный диспетчер и источники таймера. */
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { session.elapsedTime } returns elapsed
        every { session.state } returns status
        every { session.sessionStartTime } returns START
        every { progress.projects() } returns flowOf(Result.Success(emptyList()))
    }

    /** Возвращает главный диспетчер. */
    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(rows: Int = 0): TimerViewModel = TimerViewModel(
        session, progress, SavedStateHandle(mapOf("projectId" to 1L, "rowCount" to rows)),
        mockk { every { getStringRes(any()) } returns R.string.timer_switch_unsaved_rows }
    )

    /** Идущая сессия сохраняется в старый проект, на новом начинается новая. */
    @Test
    fun switchWhileRunning_savesOldSessionAndStartsNew() = runTest {
        elapsed.value = 60L
        status.value = TimerState.RUNNING
        val saved = slot<SaveSessionParams>()
        coEvery { session.saveSession(capture(saved)) } returns Result.Success(SessionId.create(1L))
        val viewModel = viewModel(rows = 7)

        viewModel.onIntent(TimerContract.Intent.SelectProject(2L))

        assertEquals(1L, saved.captured.projectId.value)
        assertEquals(7, saved.captured.rowCount.value)
        assertEquals(START + 60_000L, saved.captured.endTimestamp)
        assertEquals(2L, viewModel.state.value.projectId)
        assertEquals(0, viewModel.state.value.rowCount)
        verifyOrder {
            session.reset()
            session.start()
        }
    }

    /** На паузе сессия сохраняется, но новая сама не запускается. */
    @Test
    fun switchWhilePaused_savesWithoutStarting() = runTest {
        elapsed.value = 60L
        status.value = TimerState.PAUSED
        coEvery { session.saveSession(any()) } returns Result.Success(SessionId.create(1L))

        viewModel().onIntent(TimerContract.Intent.SelectProject(2L))

        coVerify(exactly = 1) { session.saveSession(any()) }
        verify(exactly = 0) { session.start() }
    }

    /** Сбой сохранения оставляет прежний проект и накопленное. */
    @Test
    fun failedSaveKeepsProjectAndCounters() = runTest {
        elapsed.value = 60L
        status.value = TimerState.RUNNING
        coEvery { session.saveSession(any()) } returns Result.Error(AppError.ValidationError(ErrorCode.EMPTY_SESSION))
        val viewModel = viewModel(rows = 7)

        viewModel.onIntent(TimerContract.Intent.SelectProject(2L))

        assertEquals(1L, viewModel.state.value.projectId)
        assertEquals(7, viewModel.state.value.rowCount)
        verify(exactly = 0) { session.reset() }
    }

    /** Ряды без времени сохранить нечем: проект не меняется, пользователь предупреждён. */
    @Test
    fun countedRowsWithoutTime_blockSwitch() = runTest {
        val viewModel = viewModel(rows = 3)

        viewModel.onIntent(TimerContract.Intent.SelectProject(2L))

        assertEquals(1L, viewModel.state.value.projectId)
        assertEquals(
            TimerContract.Effect.ShowError(R.string.timer_switch_unsaved_rows),
            viewModel.effect.first()
        )
    }

    /** Без накопленного проект меняется сразу. */
    @Test
    fun switchWithNothingToSave_justSelects() = runTest {
        val viewModel = viewModel()

        viewModel.onIntent(TimerContract.Intent.SelectProject(2L))

        assertEquals(2L, viewModel.state.value.projectId)
        coVerify(exactly = 0) { session.saveSession(any()) }
    }

    /** Счётчик петель показывает значение выбранного проекта, а не ноль. */
    @Test
    fun stitchCounterFollowsSelectedProject() = runTest {
        every { progress.projects() } returns flowOf(Result.Success(listOf(project(1L, 4), project(2L, 9))))
        val viewModel = viewModel()
        assertEquals(4, viewModel.state.value.currentStitch)

        viewModel.onIntent(TimerContract.Intent.SelectProject(2L))

        assertEquals(9, viewModel.state.value.currentStitch)
    }

    private fun project(id: Long, stitch: Int) = Project(
        id = ProjectId.create(id),
        name = ProjectName.create("Проект"),
        category = Category.KNITTING,
        metadata = RecordMetadata(
            createdAt = 0L,
            updatedAt = 0L,
            syncStatus = SyncStatus.PENDING
        ),
        progress = KnittingProgress(
            currentStitch = StitchCount.create(stitch)
        )
    )

    private companion object {
        const val START = 1_000L
    }
}
