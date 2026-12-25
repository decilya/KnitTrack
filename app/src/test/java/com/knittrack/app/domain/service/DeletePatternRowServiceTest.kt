package com.knittrack.app.domain.service

import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.domain.repository.PatternRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

/** Удаление ряда схемы. */
class DeletePatternRowServiceTest {
    private val patternRepository: PatternRepository = mockk()
    private val service = DeletePatternRowService(patternRepository)

    private fun pattern(): Pattern = Pattern(
        id = PatternId.create(1L),
        name = PatternName.create("Схема"),
        reading = PatternReading(
            technique = Technique.KNITTING,
            direction = PatternDirection.LTR,
            isReversible = false
        ),
        content = PatternContent(
            rows = listOf(PatternRow(PatternRowId.create(10L), RowNumber.ONE))
        )
    )

    /** Успешное удаление возвращает Unit. */
    @Test
    fun deleteSuccessReturnsUnit() = runTest {
        coEvery { patternRepository.getPatternById(any()) } returns Result.Success(pattern())
        coEvery { patternRepository.deleteRow(any()) } returns Result.Success(Unit)

        val result = service.delete(DeletePatternRowParams(PatternId.create(1L), PatternRowId.create(10L)))

        assertTrue(result is Result.Success)
    }

    /** Ряд не из схемы даёт «не найдено». */
    @Test
    fun deleteRowNotInPatternReturnsNotFound() = runTest {
        coEvery { patternRepository.getPatternById(any()) } returns Result.Success(pattern())

        val result = service.delete(DeletePatternRowParams(PatternId.create(1L), PatternRowId.create(99L)))

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.NotFoundError)
    }

    /** Ошибка базы доходит до вызывающего. */
    @Test
    fun deleteDatabaseErrorPropagates() = runTest {
        coEvery { patternRepository.getPatternById(any()) } returns Result.Success(pattern())
        coEvery { patternRepository.deleteRow(any()) } returns Result.Error(AppError.DatabaseError(RuntimeException("db")))

        val result = service.delete(DeletePatternRowParams(PatternId.create(1L), PatternRowId.create(10L)))

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.DatabaseError)
    }
}