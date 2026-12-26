package com.knittrack.app.presentation.feature_timer

import com.knittrack.app.domain.entity.KnittingProgress
import com.knittrack.app.domain.entity.RecordMetadata
import com.knittrack.app.domain.entity.StitchCount
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.ProjectTotals
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.model.SessionDraft
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.core.common.SyncStatus
import androidx.lifecycle.SavedStateHandle
import com.knittrack.app.R
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.FakeSettingsRepository
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.SessionId
import com.knittrack.app.domain.service.SaveSessionParams
import com.knittrack.app.domain.service.TimerState
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Таймер, открытый для другого проекта, не переносит и не теряет накопленную сессию. */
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

    /** Экран таймера проекта [opened], когда в проекте [owner] набрано [rows] рядов. */
    private fun viewModel(rows: Int = 0, owner: Long? = 1L, opened: Long = 2L): TimerViewModel {
        coEvery { session.restoredDraft() } returns owner?.let {
            SessionDraft(ProjectId.create(it), RowCount.create(rows))
        }
        return TimerViewModel(
            session, progress, SavedStateHandle(mapOf("projectId" to opened)),
            mockk { every { getStringRes(any()) } returns R.string.error_empty_session },
            FakeSettingsRepository()
        )
    }

    /** Идущая сессия сохраняется в старый проект, на новом начинается новая. */
    @Test
    fun switchWhileRunning_savesOldSessionAndStartsNew() = runTest {
        elapsed.value = 60L
        status.value = TimerState.RUNNING
        val saved = slot<SaveSessionParams>()
        coEvery { session.saveSession(capture(saved)) } returns Result.Success(SessionId.create(1L))
        val viewModel = viewModel(rows = 7)

        assertEquals(1L, saved.captured.projectId.value)
        assertEquals(7, saved.captured.rowCount.value)
        assertEquals(START, saved.captured.startTimestamp)
        assertEquals(60L, saved.captured.duration.seconds)
        assertEquals(2L, viewModel.state.value.projectId)
        assertEquals(0, viewModel.state.value.rowCount)
        coVerifyOrder {
            session.reset()
            session.start()
            session.saveDraft(SessionDraft(ProjectId.create(2L), RowCount.ZERO))
        }
        assertEquals(
            listOf(TimerContract.Effect.SessionSaved, TimerContract.Effect.TimerStarted),
            viewModel.effect.take(2).toList()
        )
    }

    /** На паузе сессия сохраняется, но новая сама не запускается. */
    @Test
    fun switchWhilePaused_savesWithoutStarting() = runTest {
        elapsed.value = 60L
        status.value = TimerState.PAUSED
        coEvery { session.saveSession(any()) } returns Result.Success(SessionId.create(1L))

        viewModel()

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

        assertEquals(1L, viewModel.state.value.projectId)
        assertEquals(7, viewModel.state.value.rowCount)
        coVerify(exactly = 0) { session.reset() }
    }

    /** Ряды, набранные без таймера, тоже сохраняются в старый проект до переключения. */
    @Test
    fun countedRowsWithoutTime_areSavedBeforeSwitch() = runTest {
        val saved = slot<SaveSessionParams>()
        coEvery { session.saveSession(capture(saved)) } returns Result.Success(SessionId.create(1L))
        val viewModel = viewModel(rows = 3)

        assertEquals(SaveSessionParams(ProjectId.create(1L), null, Duration.ZERO, RowCount.create(3)), saved.captured)
        assertEquals(2L, viewModel.state.value.projectId)
        assertEquals(0, viewModel.state.value.rowCount)
        verify(exactly = 0) { session.start() }
    }

    /** Без накопленного открывается запрошенный проект. */
    @Test
    fun switchWithNothingToSave_justSelects() = runTest {
        val viewModel = viewModel()

        assertEquals(2L, viewModel.state.value.projectId)
        coVerify(exactly = 0) { session.saveSession(any()) }
    }

    /** Возврат на экран своего проекта продолжает сессию с набранными рядами. */
    @Test
    fun reopeningOwnProject_restoresRows() = runTest {
        elapsed.value = 60L
        status.value = TimerState.RUNNING

        val viewModel = viewModel(rows = 7, opened = 1L)

        assertEquals(7, viewModel.state.value.rowCount)
        assertEquals(TimerState.RUNNING, viewModel.state.value.status)
        coVerify(exactly = 0) { session.saveSession(any()) }
    }

    /** Счётчик петель и сохранённые ряды берутся из открытого проекта. */
    @Test
    fun projectProgressComesFromOpenedProject() = runTest {
        every { progress.projects() } returns flowOf(Result.Success(listOf(project(1L, 4), project(2L, 9))))

        val viewModel = viewModel(owner = null)

        assertEquals(9, viewModel.state.value.currentStitch)
        assertEquals(20, viewModel.state.value.savedRowCount)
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
        totals = ProjectTotals(rows = RowCount.create(20)),
        progress = KnittingProgress(
            currentStitch = StitchCount.create(stitch)
        )
    )

    private companion object {
        const val START = 1_000L
    }
}
