package com.knittrack.app.domain.service

import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.domain.repository.PatternRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Юнит-тесты для [GetPatternByIdService].
 */
class GetPatternByIdServiceTest : BaseTest() {

    private val patternRepository: PatternRepository = mockk()
    private val service = GetPatternByIdService(patternRepository, coroutineRule.testDispatcher)

    /**
     * Успех: сервис возвращает [Result.Success] с полным [Pattern].
     */
    @Test
    fun executeReturnsPatternFromRepository() = runTest {
        val pattern = Pattern(
            id = PatternId.create(1L),
            name = PatternName.create("Схема"),
            reading = PatternReading(
                technique = Technique.KNITTING,
                direction = PatternDirection.LTR,
                isReversible = false
            )
        )
        coEvery { patternRepository.getPatternById(any()) } returns Result.Success(pattern)

        val result = service(PatternId.create(1L))

        assertTrue(result is Result.Success)
        assertEquals(pattern, (result as Result.Success).data)
    }

    /**
     * Ошибка: сервис пробрасывает [Result.Error] из репозитория.
     */
    @Test
    fun executePropagatesNotFoundError() = runTest {
        coEvery { patternRepository.getPatternById(any()) } returns
            Result.Error(AppError.NotFoundError(ErrorCode.PROJECT_NOT_FOUND, "нет"))

        val result = service(PatternId.create(999L))

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.NotFoundError)
    }
}
