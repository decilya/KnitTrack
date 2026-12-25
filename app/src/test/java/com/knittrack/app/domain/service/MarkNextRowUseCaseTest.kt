package com.knittrack.app.domain.service

import com.knittrack.app.domain.entity.RecordMetadata
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.repository.ProjectRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Юнит-тесты для [MarkNextRowUseCase].
 *
 * Проверяют цепочку: загрузка [Project] → делегирование в
 * [NextRowService.markNextRow], проброс ошибок репозитория и сервиса.
 */
class MarkNextRowUseCaseTest : BaseTest() {

    private val projectRepository: ProjectRepository = mockk()
    private val nextRowService: NextRowService = mockk()
    private val useCase = MarkNextRowUseCase(
        projectRepository,
        nextRowService,
        coroutineRule.testDispatcher
    )

    private fun project(): Project = Project(
        id = ProjectId.create(1L),
        name = ProjectName.create("Тест"),
        category = Category.KNITTING,
        metadata = RecordMetadata(
            createdAt = 0L,
            updatedAt = 0L,
            syncStatus = SyncStatus.PENDING
        )
    )

    private fun params(): MarkNextRowParams =
        MarkNextRowParams(projectId = ProjectId.create(1L))

    /**
     * Успешный путь: проект найден → NextRowService вернул RowNumber.
     */
    @Test
    fun executeReturnsRowNumberFromNextRowService() = runTest {
        coEvery { projectRepository.getProjectById(ProjectId.create(1L)) } returns Result.Success(project())
        coEvery { nextRowService.markNextRow(any()) } returns Result.Success(RowNumber.create(5))

        val result = useCase(params())

        assertTrue(result is Result.Success)
        assertEquals(5, (result as Result.Success).data.value)
        coVerify { nextRowService.markNextRow(any()) }
    }

    /**
     * Проект не найден — NotFoundError без обращения к NextRowService.
     */
    @Test
    fun executeReturnsNotFoundErrorWhenProjectMissing() = runTest {
        coEvery { projectRepository.getProjectById(ProjectId.create(1L)) } returns
            Result.Error(AppError.NotFoundError(ErrorCode.PROJECT_NOT_FOUND, "нет"))

        val result = useCase(params())

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.NotFoundError)
    }

    /**
     * NextRowService вернул ValidationError (нет схемы / последний ряд /
     * пустые rows) — пробрасываем.
     */
    @Test
    fun executeReturnsValidationErrorFromNextRowService() = runTest {
        coEvery { projectRepository.getProjectById(ProjectId.create(1L)) } returns Result.Success(project())
        coEvery { nextRowService.markNextRow(any()) } returns
            Result.Error(AppError.ValidationError(ErrorCode.INVALID_ARGUMENT, "нет схемы"))

        val result = useCase(params())

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.ValidationError)
    }

    /**
     * NextRowService вернул DatabaseError — пробрасываем.
     */
    @Test
    fun executeReturnsDatabaseErrorFromNextRowService() = runTest {
        coEvery { projectRepository.getProjectById(ProjectId.create(1L)) } returns Result.Success(project())
        coEvery { nextRowService.markNextRow(any()) } returns
            Result.Error(AppError.DatabaseError(RuntimeException("db")))

        val result = useCase(params())

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.DatabaseError)
    }
}
