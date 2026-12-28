package com.knittrack.app.domain.service

import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.repository.ProjectRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Юнит-тесты для [AddProjectService].
 *
 * Покрывают: валидацию name через Value Object, валидацию targetRowCount
 * через Project.init, трансляцию IllegalArgumentException в ValidationError,
 * установку PENDING-статуса синхронизации.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AddProjectServiceTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var projectRepository: ProjectRepository
    private lateinit var addProjectService: AddProjectService
    private lateinit var timeProvider: FakeTimeProvider

    /** Готовит моки и сервис. */
    @Before
    fun setUp() {
        projectRepository = mockk()
        timeProvider = FakeTimeProvider()
        addProjectService = AddProjectService(
            projectRepository = projectRepository,
            dispatcher = testDispatcher,
            timeProvider = timeProvider,
            uuids = UuidGenerator()
        )
    }

    /** Новый проект сохраняется со статусом PENDING и своим устойчивым ключом. */
    @Test
    fun execute_withPendingSyncStatus_savesProject() = runTest {
        val params = AddProjectParams(
            name = "Test",
            category = Category.KNITTING
        )

        coEvery { projectRepository.addProject(any()) } returns Result.Success(ProjectId.create(1L))

        val result = addProjectService(params)

        assertTrue(result is Result.Success)
        coVerify {
            projectRepository.addProject(match { project ->
                project.name.value == "Test" &&
                project.category == Category.KNITTING &&
                project.metadata.syncStatus == SyncStatus.PENDING &&
                project.uuid != null
            })
        }
    }

    /** Заданная цель по рядам попадает в проект. */
    @Test
    fun execute_withValidTargetRowCount_passesToProject() = runTest {
        coEvery { projectRepository.addProject(any()) } returns Result.Success(ProjectId.create(1L))

        val params = AddProjectParams(
            name = "Test",
            category = Category.KNITTING,
            targetRowCount = 120
        )

        val result = addProjectService(params)

        assertTrue(result is Result.Success)
        coVerify {
            projectRepository.addProject(match { it.totals.targetRows == RowCount.create(120) })
        }
    }

    /** Отрицательная цель по рядам отклоняется. */
    @Test
    fun execute_withNegativeTargetRowCount_returnsValidationError() = runTest {
        val params = AddProjectParams(
            name = "Test",
            category = Category.KNITTING,
            targetRowCount = -5
        )

        val result = addProjectService(params)

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.ValidationError)
    }

    /** Без цели проект сохраняется с пустым целевым числом рядов. */
    @Test
    fun execute_withNullTargetRowCount_passesNullToProject() = runTest {
        coEvery { projectRepository.addProject(any()) } returns Result.Success(ProjectId.create(1L))

        val params = AddProjectParams(
            name = "Test",
            category = Category.KNITTING,
            targetRowCount = null
        )

        val result = addProjectService(params)

        assertTrue(result is Result.Success)
        coVerify {
            projectRepository.addProject(match { it.totals.targetRows == null })
        }
    }

    /** Выбранная при создании схема привязывается к проекту. */
    @Test
    fun execute_withPattern_attachesIt() = runTest {
        coEvery { projectRepository.addProject(any()) } returns Result.Success(ProjectId.create(1L))
        val patternId = PatternId.create(4L)

        addProjectService(AddProjectParams(name = "Test", category = Category.KNITTING, patternId = patternId))

        coVerify { projectRepository.addProject(match { it.progress.patternId == patternId }) }
    }
}
