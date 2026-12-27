package com.knittrack.app.presentation.feature_timer

import com.knittrack.app.domain.entity.ProjectTotals
import com.knittrack.app.domain.entity.RecordMetadata
import com.knittrack.app.core.common.FakeSettingsRepository
import com.knittrack.app.core.common.ErrorStringProvider
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.ErrorMapper
import androidx.lifecycle.SavedStateHandle
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.domain.entity.SessionId
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.model.SessionDraft
import com.knittrack.app.domain.service.TimerState
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Юнит-тесты для [TimerViewModel].
 *
 * Покрывают:
 * - защиту от запуска без выбранного проекта;
 * - идемпотентность сохранения сессии (double-tap guard).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TimerViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val errorStringProvider = mockk<ErrorStringProvider>(relaxed = true)

    private lateinit var sessionCoordinator: TimerSessionCoordinator
    private lateinit var progressCoordinator: ProjectProgressCoordinator

    @Before
    /** Настраивает мок-провайдер строковых ресурсов для тестов. */
    fun setupProvider() {
        every { errorStringProvider.getStringRes(any()) } answers { ErrorMapper.map(firstArg()) }
    }

    /** Подменяет диспетчер и готовит моки. */
    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        sessionCoordinator = mockk(relaxed = true)
        progressCoordinator = mockk()

        // combine в init ViewModel подписывается на StateFlow координатора.
        // relaxed mock без этих every упал бы на cast.
        every { sessionCoordinator.elapsedTime } returns MutableStateFlow(0L)
        every { sessionCoordinator.state } returns MutableStateFlow(TimerState.IDLE)
        every { sessionCoordinator.sessionStartTime } returns 0L
        coEvery { sessionCoordinator.restoredDraft() } returns null

        every { progressCoordinator.projects() } returns flowOf(Result.Success(emptyList()))
        coEvery { progressCoordinator.moveChart(any()) } returns Result.Success(Unit)
    }

    /** Возвращает главный диспетчер. */
    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /**
     * Без выбранного проекта Start эмитит NavigateToProjects
     * и НЕ вызывает timerManager.start().
     */
    @Test
    fun startWithoutProjectId_navigatesToProjects() = runTest {

        val viewModel = TimerViewModel(
            sessionCoordinator,
            progressCoordinator,
            SavedStateHandle(),
            errorStringProvider, FakeSettingsRepository()
        )

        val effectDeferred = async { viewModel.effect.first() }
        viewModel.onIntent(TimerContract.Intent.Start)

        val effect = effectDeferred.await()

        assertEquals(TimerContract.Effect.NavigateToProjects, effect)
        verify(exactly = 0) { sessionCoordinator.start() }
    }

    /**
     * Double-tap SaveSession: второй вызов игнорируется, пока первый
     * не завершён. saveSessionService вызывается ровно один раз.
     */
    @Test
    fun doubleTapSaveSession_secondCallIgnored() = runTest {
        every { sessionCoordinator.elapsedTime } returns MutableStateFlow(120L)
        every { sessionCoordinator.sessionStartTime } returns 1_000L

        // Заставляем сохранение "висеть" — иначе на Unconfined оно завершится
        // мгновенно, и второй вызов пройдёт guard.
        coEvery { sessionCoordinator.saveSession(any()) } coAnswers {
            delay(100)
            Result.Success(SessionId.create(1L))
        }

        val viewModel = TimerViewModel(
            sessionCoordinator,
            progressCoordinator,
            SavedStateHandle(mapOf("projectId" to 1L)),
            errorStringProvider, FakeSettingsRepository()
        )

        viewModel.onIntent(TimerContract.Intent.SaveSession)
        viewModel.onIntent(TimerContract.Intent.SaveSession)

        advanceUntilIdle()

        coVerify(exactly = 1) { sessionCoordinator.saveSession(any()) }
        assertEquals(false, viewModel.state.value.isSaving)
    }

    /**
     * Цель проекта попадает в State.
     */
    @Test
    fun openedProject_setsTargetRowCount() = runTest {
        val project = Project(
            id = ProjectId.create(1L),
            name = ProjectName.create("Test"),
            category = Category.KNITTING,
            metadata = RecordMetadata(
                createdAt = 0L,
                updatedAt = 0L,
                syncStatus = SyncStatus.PENDING
            ),
            totals = ProjectTotals(
                targetRows = RowCount.create(120)
            )
        )
        every { progressCoordinator.projects() } returns flowOf(Result.Success(listOf(project)))

        val viewModel = TimerViewModel(sessionCoordinator, progressCoordinator, SavedStateHandle(mapOf("projectId" to 1L)), errorStringProvider, FakeSettingsRepository())

        assertEquals(120, viewModel.state.value.targetRowCount)
    }

    /** Каждое изменение счётчика запоминается вместе с проектом. */
    @Test
    fun rowChangesArePersistedWithProject() = runTest {
        val viewModel = TimerViewModel(
            sessionCoordinator,
            progressCoordinator,
            SavedStateHandle(mapOf("projectId" to 5L)),
            errorStringProvider, FakeSettingsRepository()
        )

        viewModel.onIntent(TimerContract.Intent.IncrementRow)

        coVerify { sessionCoordinator.saveDraft(SessionDraft(ProjectId.create(5L), RowCount.create(1))) }
    }

    /** Сохранить время без проекта нельзя: пользователь отправляется его выбирать. */
    @Test
    fun saveWithoutProject_navigatesToProjects() = runTest {
        val viewModel = TimerViewModel(sessionCoordinator, progressCoordinator, SavedStateHandle(), errorStringProvider, FakeSettingsRepository())

        viewModel.onIntent(TimerContract.Intent.SaveSession)

        assertEquals(TimerContract.Effect.NavigateToProjects, viewModel.effect.first())
    }

    /**
     * Start с проектом запускает таймер и запоминает владельца сессии.
     */
    @Test
    fun start_callsTimerManagerStart() = runTest {
        val viewModel = TimerViewModel(
            sessionCoordinator,
            progressCoordinator,
            SavedStateHandle(mapOf("projectId" to 1L)),
            errorStringProvider, FakeSettingsRepository()
        )
        viewModel.onIntent(TimerContract.Intent.Start)

        verify { sessionCoordinator.start() }
        coVerify { sessionCoordinator.saveDraft(SessionDraft(ProjectId.create(1L), RowCount.ZERO)) }
    }

    /**
     * Ошибка потока проектов уходит в ShowError, а не проглатывается.
     */
    @Test
    fun getAllProjects_error_emitsShowError() = runTest {
        every { progressCoordinator.projects() } returns flowOf(
            Result.Error(AppError.UnknownError(RuntimeException("boom")))
        )
        val viewModel = TimerViewModel(
            sessionCoordinator,
            progressCoordinator,
            SavedStateHandle(),
            errorStringProvider, FakeSettingsRepository()
        )

        val effect = viewModel.effect.first()

        assertTrue(effect is TimerContract.Effect.ShowError)
        assertEquals(
            ErrorMapper.map(ErrorCode.UNKNOWN_ERROR),
            (effect as TimerContract.Effect.ShowError).messageResId
        )
    }

    /** Забытый таймер останавливается и не сохраняется, пока человек не подтвердит или не поправит время. */
    @Test
    fun forgottenTimerAsksForTime() = runTest {
        val night = 9 * 3_600L
        every { sessionCoordinator.elapsedTime } returns MutableStateFlow(night)
        coEvery { sessionCoordinator.saveSession(any()) } returns Result.Success(SessionId.create(1L))
        val viewModel = TimerViewModel(
            sessionCoordinator, progressCoordinator, SavedStateHandle(mapOf("projectId" to 1L)),
            errorStringProvider, FakeSettingsRepository()
        )

        viewModel.onIntent(TimerContract.Intent.SaveSession)
        assertEquals(Duration.create(night), viewModel.state.value.doubtfulTime)
        verify { sessionCoordinator.pause() }
        viewModel.onIntent(TimerContract.Intent.PostponeSaving)
        assertEquals(null, viewModel.state.value.doubtfulTime)
        coVerify(exactly = 0) { sessionCoordinator.saveSession(any()) }

        viewModel.onIntent(TimerContract.Intent.SaveSession)
        viewModel.onIntent(TimerContract.Intent.ConfirmTime(Duration.create(1_800L)))
        coVerify(exactly = 1) { sessionCoordinator.saveSession(match { it.duration == Duration.create(1_800L) }) }
    }
}
