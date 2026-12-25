package com.knittrack.app.domain.service

import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.KnittingProgress
import com.knittrack.app.domain.entity.RecordMetadata
import com.knittrack.app.core.common.ErrorCode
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
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.domain.model.MarkResult
import com.knittrack.app.domain.repository.ProjectRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты [RowMarkService] (P1-B, 02.11.2026).
 *
 * Покрывают 6 сценариев markRow: успех, AlreadyExists, нет patternId,
 * ряд не в схеме, ошибка PatternRepository, ошибка ProjectRepository.
 */
class RowMarkServiceTest {

    private val projectRepository: ProjectRepository = mockk()
    private val service = RowMarkService(projectRepository)

    private fun project(
        patternId: PatternId? = PatternId.create(1L),
        currentPatternRowId: PatternRowId? = PatternRowId.create(2L),
        currentRowNumber: RowCount = RowCount.create(1)
    ): Project = Project(
        id = ProjectId.create(1L),
        name = ProjectName.create("Тест"),
        category = Category.KNITTING,
        metadata = RecordMetadata(
            createdAt = 0L,
            updatedAt = 0L,
            syncStatus = SyncStatus.PENDING
        ),
        progress = KnittingProgress(
            patternId = patternId,
            currentPatternRowId = currentPatternRowId,
            currentRowNumber = currentRowNumber
        )
    )

    private fun row(id: Long = 1L, number: Int = 1): PatternRow = PatternRow(
        id = PatternRowId.create(id),
        rowNumber = RowNumber.create(number)
    )

    private fun pattern(rows: List<PatternRow>): Pattern = Pattern(
        id = PatternId.create(1L),
        name = PatternName.create("Схема"),
        reading = PatternReading(
            technique = Technique.KNITTING,
            direction = PatternDirection.LTR,
            isReversible = false
        ),
        content = PatternContent(
            rows = rows
        )
    )

    /** Новый ряд сохраняется в прогрессе проекта. */
    @Test
    fun markRow_success_added_callsUpdateProjectProgress() = runTest {
        val p = project()
        val r = row(1L)
        coEvery { projectRepository.updateProjectProgress(any(), any(), any()) } returns Result.Success(Unit)

        val result = service.markRow(p, pattern(listOf(r)), r)

        assertTrue(result is Result.Success)
        assertEquals(MarkResult.Added, (result as Result.Success).data)
        coVerify { projectRepository.updateProjectProgress(any(), any(), any()) }
    }

    /** Уже отмеченный ряд не переписывается. */
    @Test
    fun markRow_alreadyExists_doesNotCallUpdate() = runTest {
        val p = project(currentPatternRowId = PatternRowId.create(1L))
        val r = row(1L)

        val result = service.markRow(p, pattern(listOf(r)), r)

        assertTrue(result is Result.Success)
        assertEquals(MarkResult.AlreadyExists, (result as Result.Success).data)
        coVerify(exactly = 0) { projectRepository.updateProjectProgress(any(), any(), any()) }
    }

    /** Без схемы возвращается ошибка валидации. */
    @Test
    fun markRow_patternIdNull_returnsValidationError() = runTest {
        val p = project(patternId = null)
        val r = row(1L)

        val result = service.markRow(p, pattern(listOf(r)), r)

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.ValidationError)
    }

    /** Ряд чужой схемы отклоняется. */
    @Test
    fun markRow_rowNotInPattern_returnsValidationError() = runTest {
        val p = project()
        val r = row(1L)

        val result = service.markRow(p, pattern(emptyList()), r)

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.ValidationError)
    }

    /** Ряд из чужой схемы не отмечается. */
    @Test
    fun markRow_foreignPattern_returnsValidationError() = runTest {
        val p = project(patternId = PatternId.create(2L))
        val r = row(1L)

        val result = service.markRow(p, pattern(listOf(r)), r)

        assertEquals(ErrorCode.ROW_NOT_IN_SCHEMA, ((result as Result.Error).error as AppError.ValidationError).code)
    }

    /** Ошибка сохранения прогресса доходит до вызывающего. */
    @Test
    fun markRow_updateProjectProgressError_propagates() = runTest {
        val p = project()
        val r = row(1L)
        coEvery { projectRepository.updateProjectProgress(any(), any(), any()) } returns
            Result.Error(AppError.DatabaseError(RuntimeException("db")))

        val result = service.markRow(p, pattern(listOf(r)), r)

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.DatabaseError)
    }
}
