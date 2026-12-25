package com.knittrack.app.domain.service
import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.repository.ProjectRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
/** Удаление проекта. */
class DeleteProjectServiceTest : BaseTest() {
    private val projectRepository: ProjectRepository = mockk()
    private val service = DeleteProjectService(projectRepository, coroutineRule.testDispatcher)
    /** Успешное удаление возвращает Success. */
    @Test
    fun executeReturnsSuccessOnDelete() = runTest {
        coEvery { projectRepository.deleteProject(ProjectId.create(1L)) } returns Result.Success(Unit)
        val result = service(ProjectId.create(1L))
        assertTrue(result is Result.Success)
        coVerify { projectRepository.deleteProject(ProjectId.create(1L)) }
    }
}
