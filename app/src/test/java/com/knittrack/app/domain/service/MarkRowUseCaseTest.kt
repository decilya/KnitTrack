package com.knittrack.app.domain.service

import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.domain.model.MarkResult
import com.knittrack.app.domain.repository.PatternRepository
import com.knittrack.app.domain.repository.ProjectRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Юнит-тесты для [MarkRowUseCase].
 *
 * Проверяют цепочку: загрузка [Project] → загрузка [Pattern] → поиск
 * [PatternRow] по id → делегирование в [RowMarkService.markRow],
 * а также обработку ошибок на каждом шаге.
 */
class MarkRowUseCaseTest : BaseTest() {

    private val projectRepository: ProjectRepository = mockk()
    private val patternRepository: PatternRepository = mockk()
    private val rowMarkService: RowMarkService = mockk()
    private val useCase = MarkRowUseCase(
        projectRepository,
        patternRepository,
        rowMarkService,
        coroutineRule.testDispatcher
    )

    private fun project(patternId: PatternId? = PatternId.create(1L)): Project = Project(
        id = ProjectId.create(1L),
        name = ProjectName.create("Тест"),
        category = Category.KNITTING,
        createdAt = 0L,
        updatedAt = 0L,
        patternId = patternId,
        syncStatus = SyncStatus.PENDING
    )

    private fun row(id: Long = 10L): PatternRow = PatternRow(
        id = PatternRowId.create(id),
        rowNumber = RowNumber.create(1)
    )

    private fun pattern(rows: List<PatternRow> = listOf(row())): Pattern = Pattern(
        id = PatternId.create(1L),
        name = PatternName.create("Схема"),
        technique = Technique.KNITTING,
        direction = PatternDirection.LTR,
        isReversible = false,
        rows = rows
    )

    private fun params(rowId: Long = 10L): MarkRowParams =
        MarkRowParams(projectId = ProjectId.create(1L), rowId = PatternRowId.create(rowId))

    /**
     * Успешный путь: project + pattern + row найдены → RowMarkService вернул Added.
     */
    @Test
    fun executeReturnsAddedWhenAllAggregatesFound() = runTest {
        coEvery { projectRepository.getProjectById(ProjectId.create(1L)) } returns Result.Success(project())
        coEvery { patternRepository.getPatternById(any()) } returns Result.Success(pattern())
        coEvery { rowMarkService.markRow(any(), any(), any()) } returns Result.Success(MarkResult.Added)

        val result = useCase(params())

        assertTrue(result is Result.Success)
        assertEquals(MarkResult.Added, (result as Result.Success).data)
        coVerify { rowMarkService.markRow(any(), any(), any()) }
    }

    /**
     * RowMarkService вернул AlreadyExists — пробрасываем как Success.
     */
    @Test
    fun executeReturnsAlreadyExistsFromProgressService() = runTest {
        coEvery { projectRepository.getProjectById(ProjectId.create(1L)) } returns Result.Success(project())
        coEvery { patternRepository.getPatternById(any()) } returns Result.Success(pattern())
        coEvery { rowMarkService.markRow(any(), any(), any()) } returns
            Result.Success(MarkResult.AlreadyExists)

        val result = useCase(params())

        assertTrue(result is Result.Success)
        assertEquals(MarkResult.AlreadyExists, (result as Result.Success).data)
    }

    /**
     * Проект не найден — NotFoundError без обращения к pattern/RowMarkService.
     */
    @Test
    fun executeReturnsNotFoundErrorWhenProjectMissing() = runTest {
        coEvery { projectRepository.getProjectById(ProjectId.create(99L)) } returns
            Result.Error(AppError.NotFoundError(ErrorCode.PROJECT_NOT_FOUND, "нет"))

        val result = useCase(MarkRowParams(projectId = ProjectId.create(99L), rowId = PatternRowId.create(10L)))

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.NotFoundError)
    }

    /**
     * У проекта нет patternId — ValidationError.
     */
    @Test
    fun executeReturnsValidationErrorWhenProjectHasNoPattern() = runTest {
        coEvery { projectRepository.getProjectById(ProjectId.create(1L)) } returns Result.Success(project(patternId = null))

        val result = useCase(params())

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.ValidationError)
    }

    /**
     * PatternRepository вернул ошибку — пробрасываем.
     */
    @Test
    fun executeReturnsPatternRepositoryError() = runTest {
        coEvery { projectRepository.getProjectById(ProjectId.create(1L)) } returns Result.Success(project())
        coEvery { patternRepository.getPatternById(any()) } returns
            Result.Error(AppError.DatabaseError(RuntimeException("db")))

        val result = useCase(params())

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.DatabaseError)
    }

    /**
     * Ряд не найден в pattern.rows — ValidationError.
     */
    @Test
    fun executeReturnsValidationErrorWhenRowMissingInPattern() = runTest {
        coEvery { projectRepository.getProjectById(ProjectId.create(1L)) } returns Result.Success(project())
        coEvery { patternRepository.getPatternById(any()) } returns
            Result.Success(pattern(rows = emptyList()))

        val result = useCase(params())

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.ValidationError)
    }

    /**
     * RowMarkService вернул ошибку — пробрасываем.
     */
    @Test
    fun executeReturnsProgressServiceError() = runTest {
        coEvery { projectRepository.getProjectById(ProjectId.create(1L)) } returns Result.Success(project())
        coEvery { patternRepository.getPatternById(any()) } returns Result.Success(pattern())
        coEvery { rowMarkService.markRow(any(), any(), any()) } returns
            Result.Error(AppError.ValidationError(ErrorCode.INVALID_ARGUMENT, "чужой ряд"))

        val result = useCase(params())

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.ValidationError)
    }
}
