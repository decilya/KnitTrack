package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.repository.PatternRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Добавление символа в легенду схемы. */
class AddSymbolUseCaseTest : BaseTest() {
    private val repo: PatternRepository = mockk()
    private val useCase = AddSymbolUseCase(repo, UuidGenerator(), coroutineRule.testDispatcher)

    private fun params(): AddSymbolParams = AddSymbolParams(
        patternId = PatternId.create(1L),
        displayName = "Новый",
        textGlyph = "X"
    )

    /** Одинаково названные символы — разные: код каждому даёт приложение. */
    @Test
    fun everySymbolGetsItsOwnCode() = runTest {
        coEvery { repo.addSymbol(any()) } returns Result.Success(Unit)

        val codes = List(2) { (useCase(params()) as Result.Success).data.code }

        assertEquals(2, codes.toSet().size)
    }

    /**
     * Проверяет, что ошибка БД при попытке сохранить символ пробрасывается наружу.
     */
    @Test
    fun addDatabaseErrorOnAddSymbolPropagates() = runTest {
        coEvery { repo.addSymbol(any()) } returns Result.Error(AppError.DatabaseError(RuntimeException("db")))

        val result = useCase(params())

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.DatabaseError)
    }
}