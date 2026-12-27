package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.repository.PatternRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Правила [UpdatePatternRowNumberUseCase]; сам сдвиг рядов проверяет PatternRowNumberingRoomTest. */
class UpdatePatternRowNumberUseCaseTest : BaseTest() {

    private val patternRepository: PatternRepository = mockk {
        coEvery { existsRow(PATTERN, ROW) } returns Result.Success(true)
        coEvery { existsRow(PATTERN, FOREIGN_ROW) } returns Result.Success(false)
        coEvery { getRowCount(PATTERN) } returns Result.Success(ROW_COUNT)
        coEvery { updateRowNumber(any(), any(), any()) } returns Result.Success(Unit)
    }
    private val useCase = UpdatePatternRowNumberUseCase(patternRepository, coroutineRule.testDispatcher)

    /** Последний номер схемы ещё допустим. */
    @Test
    fun rowMovesUpToLastNumber() = runTest {
        assertEquals(Result.Success(Unit), useCase(params(ROW, ROW_COUNT)))

        coVerify(exactly = 1) { patternRepository.updateRowNumber(PATTERN, ROW, RowNumber.create(ROW_COUNT)) }
    }

    /** Номер за концом схемы и ряд другой схемы отклоняются без записи. */
    @Test
    fun invalidMoveIsRejected() = runTest {
        assertEquals(
            Result.Error(AppError.ValidationError(ErrorCode.ROW_NUMBER_OUT_OF_BOUNDS, "new=6, total=5")),
            useCase(params(ROW, ROW_COUNT + 1))
        )
        assertEquals(
            Result.Error(AppError.NotFoundError(ErrorCode.ROW_NOT_FOUND, "id=99")),
            useCase(params(FOREIGN_ROW, 1))
        )

        coVerify(exactly = 0) { patternRepository.updateRowNumber(any(), any(), any()) }
    }

    private fun params(row: PatternRowId, number: Int) =
        UpdatePatternRowNumberParams(PATTERN, row, RowNumber.create(number))

    private companion object {
        const val ROW_COUNT = 5
        val PATTERN = PatternId.create(1L)
        val ROW = PatternRowId.create(10L)
        val FOREIGN_ROW = PatternRowId.create(99L)
    }
}
