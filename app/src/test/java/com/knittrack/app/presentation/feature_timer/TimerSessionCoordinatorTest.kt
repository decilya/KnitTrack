package com.knittrack.app.presentation.feature_timer

import com.knittrack.app.domain.service.SaveSessionService
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.service.TimerService
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import com.knittrack.app.domain.model.SessionDraft
import com.knittrack.app.domain.repository.SessionDraftRepository
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Тесты [TimerSessionCoordinator] (P1-C, 02.11.2026).
 *
 * Проверяют согласованность таймера и незавершённой сессии.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TimerSessionCoordinatorTest {

    private val timerService: TimerService = mockk(relaxed = true)
    private val saveSessionService: SaveSessionService = mockk()
    private val draftRepository: SessionDraftRepository = mockk(relaxed = true)
    private val coordinator = TimerSessionCoordinator(timerService, saveSessionService, draftRepository)

    /** Сброс обнуляет таймер и забывает владельца сессии. */
    @Test
    fun reset_clearsTimerAndDraft() = runTest {
        coordinator.reset()

        verify(exactly = 1) { timerService.reset() }
        coVerify(exactly = 1) { draftRepository.clear() }
    }

    /** Незавершённая сессия читается только после восстановления таймера. */
    @Test
    fun restoredDraft_waitsForTimer() = runTest {
        val restored = MutableStateFlow(false)
        val draft = SessionDraft(ProjectId.create(1L), RowCount.create(3))
        every { timerService.isRestored } returns restored
        coEvery { draftRepository.find() } returns draft

        val restoredDraft = async { coordinator.restoredDraft() }
        runCurrent()
        coVerify(exactly = 0) { draftRepository.find() }
        restored.value = true

        assertEquals(draft, restoredDraft.await())
    }
}
