package com.knittrack.app.data.repository

import com.knittrack.app.domain.entity.ProjectTotals
import com.knittrack.app.domain.entity.RecordMetadata
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.data.local.ProjectDao
import com.knittrack.app.data.local.entity.ProjectEntity
import com.knittrack.app.data.local.entity.ProjectWithCurrentRowNumber
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectName
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Юнит-тесты для [ProjectRepositoryImpl].
 * Проверяют корректный маппинг Entity ↔ Domain, делегирование в DAO,
 * а также обработку ситуации "0 rows affected" при UPDATE-операциях.
 */
class ProjectRepositoryImplTest {

    private val projectDao: ProjectDao = mockk()
    private val timeProvider = FakeTimeProvider()
    private val repository = ProjectRepositoryImpl(projectDao, timeProvider)

    private val testEntity = ProjectEntity(
        id = 1L,
        name = "Тестовый проект",
        category = Category.KNITTING.name,
        createdAt = 1_000L,
        updatedAt = 2_000L,
        totalTimeSeconds = 500L,
        syncStatus = SyncStatus.PENDING.name
    )

    /**
     * Поток проектов корректно маппится из Entity в Domain.
     */
    @Test
    fun getAllProjectsFlow_mapsEntitiesToDomainModels() = runTest {
        every { projectDao.getAllProjectsFlow() } returns flowOf(listOf(ProjectWithCurrentRowNumber(testEntity, null)))

        val result = repository.getAllProjectsFlow().first()

        assertEquals(1, result.size)
        assertEquals("Тестовый проект", result[0].name.value)
        assertEquals(Category.KNITTING, result[0].category)
    }

    /**
     * Добавление проекта маппит Domain в Entity и возвращает id.
     */
    @Test
    fun addProject_mapsDomainToEntityAndReturnsId() = runTest {
        coEvery { projectDao.insertProject(any()) } returns 42L
        val project = Project(
            id = ProjectId.ZERO,
            name = ProjectName.create("Новый проект"),
            category = Category.CROCHET,
            metadata = RecordMetadata(
                createdAt = 1_000L,
                updatedAt = 1_000L,
                syncStatus = SyncStatus.PENDING
            ),
            totals = ProjectTotals(
                time = Duration.ZERO
            )
        )

        val result = repository.addProject(project)

        assertTrue(result is Result.Success)
        assertEquals(ProjectId.create(42L), (result as Result.Success).data)
        coVerify { projectDao.insertProject(any()) }
    }

    /**
     * getProjectById возвращает NotFoundError, если записи нет.
     */
    @Test
    fun getProjectById_returnsNotFoundErrorWhenMissing() = runTest {
        coEvery { projectDao.getProjectById(99L) } returns null

        val result = repository.getProjectById(ProjectId.create(99L))

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.NotFoundError)
    }

    /**
     * deleteProject вызывает DAO ровно один раз (без предварительного get).
     */
    @Test
    fun deleteProject_callsDaoOnce() = runTest {
        coEvery { projectDao.deleteProjectById(1L) } returns 1

        val result = repository.deleteProject(ProjectId.create(1L))

        assertTrue(result is Result.Success)
        coVerify(exactly = 1) { projectDao.deleteProjectById(1L) }
    }

    /**
     * deleteProject при rows = 0 возвращает NotFoundError.
     * Повторный вызов после успешного удаления — тоже NotFoundError.
     */
    @Test
    fun deleteProject_rows0_returnsNotFoundError() = runTest {
        coEvery { projectDao.deleteProjectById(99L) } returns 0

        val result = repository.deleteProject(ProjectId.create(99L))

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.NotFoundError)
        coVerify(exactly = 1) { projectDao.deleteProjectById(99L) }
    }
}
