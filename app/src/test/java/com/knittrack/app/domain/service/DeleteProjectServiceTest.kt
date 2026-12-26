package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.model.SessionDraft
import com.knittrack.app.domain.repository.ProjectRepository
import com.knittrack.app.domain.repository.SessionDraftRepository
import com.knittrack.app.domain.repository.SessionRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Удаление проекта и незавершённая сессия: считается потерянной и не остаётся без владельца. */
class DeleteProjectServiceTest : BaseTest() {

    private val id = ProjectId.create(1L)
    private val projects: ProjectRepository = mockk()
    private val sessions: SessionRepository = mockk()
    private val drafts: SessionDraftRepository = mockk()
    private val timer: TimerService = mockk(relaxUnitFun = true)
    private val deleteProject = DeleteProjectService(projects, drafts, timer, coroutineRule.testDispatcher)
    private val countSessions = CountProjectSessionsService(sessions, drafts, coroutineRule.testDispatcher)

    /** Проект удаляется, таймер восстановлен. */
    @Before
    fun prepareSuccess() {
        every { timer.isRestored } returns MutableStateFlow(true)
        coEvery { projects.deleteProject(id) } returns Result.Success(Unit)
        coEvery { drafts.clear() } returns Result.Success(Unit)
    }

    private fun sessionRunsIn(projectId: Long) {
        coEvery { drafts.find() } returns SessionDraft(ProjectId.create(projectId), RowCount.create(2))
    }

    /** Идущая сессия удалённого проекта кончается вместе с ним. */
    @Test
    fun ownSessionEnds() = runTest {
        sessionRunsIn(1L)

        assertEquals(Result.Success(Unit), deleteProject(id))

        verify(exactly = 1) { timer.reset() }
        coVerify(exactly = 1) { drafts.clear() }
    }

    /** Сессия другого проекта продолжается. */
    @Test
    fun foreignSessionContinues() = runTest {
        sessionRunsIn(2L)

        deleteProject(id)

        verify(exactly = 0) { timer.reset() }
        coVerify(exactly = 0) { drafts.clear() }
    }

    /** Проект не удалился — его сессия цела. */
    @Test
    fun failedDeletionKeepsSession() = runTest {
        sessionRunsIn(1L)
        val error = Result.Error(AppError.NotFoundError(ErrorCode.PROJECT_NOT_FOUND, "id=1"))
        coEvery { projects.deleteProject(id) } returns error

        assertEquals(error, deleteProject(id))

        verify(exactly = 0) { timer.reset() }
    }

    /** Незавершённая сессия входит в число теряемых, чужая — нет. */
    @Test
    fun unfinishedSessionIsCounted() = runTest {
        coEvery { sessions.getSessionsByProjectId(id) } returns Result.Success(listOf(mockk(), mockk()))

        val counts = listOf(1L, 2L).map { owner ->
            sessionRunsIn(owner)
            countSessions(id)
        }

        assertEquals(listOf(Result.Success(3), Result.Success(2)), counts)
    }
}
