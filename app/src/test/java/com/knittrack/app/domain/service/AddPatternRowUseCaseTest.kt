package com.knittrack.app.domain.service

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.repository.PatternRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Правила [AddPatternRowUseCase]; номер нового ряда проверяет PatternRowNumberingRoomTest. */
class AddPatternRowUseCaseTest : BaseTest() {

    private val pattern = PatternId.create(1L)
    private val patternRepository: PatternRepository = mockk {
        coEvery { getRowCount(pattern) } returnsMany
            listOf(PatternContent.MAX_ROWS - 1, PatternContent.MAX_ROWS).map { Result.Success(it) }
        coEvery { addRow(pattern) } returns Result.Success(Unit)
    }

    /** Ряды добавляются до предела, а сверх него — нет. */
    @Test
    fun rowsAreAddedUpToTheLimit() = runTest {
        val useCase = AddPatternRowUseCase(patternRepository, coroutineRule.testDispatcher)

        assertEquals(Result.Success(Unit), useCase(pattern))
        assertEquals(
            Result.Error(AppError.ValidationError(ErrorCode.INVALID_ROW_COUNT, "total=${PatternContent.MAX_ROWS}")),
            useCase(pattern)
        )

        coVerify(exactly = 1) { patternRepository.addRow(pattern) }
    }
}
