package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.domain.repository.PatternRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Создание новой схемы. */
class CreatePatternUseCaseTest : BaseTest() {

    private val repository: PatternRepository = mockk()
    private val useCase = CreatePatternUseCase(repository, UuidGenerator(), coroutineRule.testDispatcher)

    private fun params(rows: Int): CreatePatternParams = CreatePatternParams(
        name = PatternName.create("Схема"),
        technique = Technique.KNITTING,
        direction = PatternDirection.LTR,
        rowCount = RowCount.create(rows)
    )

    /** Репозиторию передаётся схема без рядов, но уже со своим ключом. */
    @Test
    fun execute_callsRepositoryWithEmptyRows() = runTest {
        val captured = slot<Pattern>()
        coEvery { repository.addPattern(capture(captured), RowCount.create(2)) } returns
            Result.Success(PatternId.create(4L))

        val result = useCase(params(2))

        assertTrue(result is Result.Success)
        assertTrue(captured.captured.content.rows.isEmpty())
        assertEquals("Схема", captured.captured.name.value)
        assertNotNull(captured.captured.uuid)
    }

    /** Схема без рядов отклоняется. */
    @Test
    fun execute_rowCountZero_returnsValidationError() = runTest {
        val result = useCase(params(0))

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.ValidationError)
        coVerify(exactly = 0) { repository.addPattern(any(), any()) }
    }

    /** Ошибка репозитория доходит до вызывающего. */
    @Test
    fun execute_repositoryError_propagates() = runTest {
        val error = AppError.DatabaseError(IllegalStateException("db"))
        coEvery { repository.addPattern(any(), any()) } returns Result.Error(error)

        val result = useCase(params(2))

        assertEquals(error, (result as Result.Error).error)
    }
}
