package com.knittrack.app.domain.service

import com.knittrack.app.domain.entity.ProjectTotals
import com.knittrack.app.domain.entity.RecordMetadata
import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.repository.ProjectRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Юнит-тесты для [GetAllProjectsService].
 * Проверяют, что сервис возвращает поток [Result.Success] с маппингом
 * Domain-проектов без изменений.
 */
class GetAllProjectsServiceTest : BaseTest() {

    private val projectRepository: ProjectRepository = mockk()
    private val service = GetAllProjectsService(projectRepository, coroutineRule.testDispatcher)

    /**
     * Проверяет, что сервис эмитит [Result.Success] со списком проектов,
     * полученных из репозитория.
     */
    @Test
    fun executeReturnsFlowOfProjects() = runTest {
        val projects = listOf(
            Project(
                id = ProjectId.create(1L),
                name = ProjectName.create("P1"),
                category = Category.KNITTING,
                metadata = RecordMetadata(
                    createdAt = 0L,
                    updatedAt = 0L,
                    syncStatus = SyncStatus.SYNCED
                ),
                totals = ProjectTotals(
                    time = Duration.ZERO
                )
            )
        )
        coEvery { projectRepository.getAllProjectsFlow() } returns flowOf(projects)
        val resultList = service(Unit).toList()
        assertEquals(1, resultList.size)
        assertTrue(resultList[0] is Result.Success<*>)
        assertEquals(projects, (resultList[0] as Result.Success<*>).data)
    }
}
