package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.repository.PatternRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Правила [DeletePatternRowUseCase]. */
class DeletePatternRowUseCaseTest : BaseTest() {

    private val patternRepository: PatternRepository = mockk()
    private val useCase = DeletePatternRowUseCase(patternRepository, coroutineRule.testDispatcher)

    /** Исход удаления решает хранилище: ошибка базы доходит до вызывающего. */
    @Test
    fun rowOfPatternIsDeleted() = runTest {
        val failure = Result.Error(AppError.DatabaseError(IllegalStateException("db")))
        coEvery { patternRepository.existsRow(PATTERN, ROW) } returns Result.Success(true)
        coEvery { patternRepository.deleteRow(ROW) } returnsMany listOf(Result.Success(Unit), failure)

        assertEquals(Result.Success(Unit), useCase(DeletePatternRowParams(PATTERN, ROW)))
        assertEquals(failure, useCase(DeletePatternRowParams(PATTERN, ROW)))
    }

    /** Ряд другой схемы не удаляется. */
    @Test
    fun rowOfAnotherPatternIsKept() = runTest {
        coEvery { patternRepository.existsRow(PATTERN, ROW) } returns Result.Success(false)

        val outcome = useCase(DeletePatternRowParams(PATTERN, ROW))

        assertEquals(Result.Error(AppError.NotFoundError(ErrorCode.ROW_NOT_FOUND, "id=10")), outcome)
        coVerify(exactly = 0) { patternRepository.deleteRow(any()) }
    }

    private companion object {
        val PATTERN = PatternId.create(1L)
        val ROW = PatternRowId.create(10L)
    }
}
