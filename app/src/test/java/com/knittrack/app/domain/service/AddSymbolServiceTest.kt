package com.knittrack.app.domain.service

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import com.knittrack.app.domain.repository.PatternRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

/** Добавление символа в легенду схемы. */
class AddSymbolServiceTest {
    private val repo: PatternRepository = mockk()
    private val service = AddSymbolService(repo)

    private fun params(): AddSymbolParams = AddSymbolParams(
        patternId = PatternId.create(1L),
        code = "NEW",
        displayName = "Новый",
        textGlyph = "X"
    )

    /**
     * Проверяет успешное добавление нового кастомного символа.
     */
    @Test
    fun addSuccess() = runTest {
        coEvery { repo.getSymbolsForPattern(any()) } returns Result.Success(emptyList())
        coEvery { repo.addSymbol(any()) } returns Result.Success(Unit)

        val result = service.add(params())

        assertTrue(result is Result.Success)
        assertTrue((result as Result.Success).data.code == "NEW")
    }

    /**
     * Проверяет, что при попытке добавить символ с уже существующим кодом
     * возвращается ValidationError.
     */
    @Test
    fun addDuplicateCodeReturnsValidationError() = runTest {
        val existing = Symbol("NEW", null, "Существующий", "Y", SymbolCategory.STANDARD)
        coEvery { repo.getSymbolsForPattern(any()) } returns Result.Success(listOf(existing))

        val result = service.add(params())

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.ValidationError)
    }

    /**
     * Проверяет, что ошибка БД при попытке сохранить символ пробрасывается наружу.
     */
    @Test
    fun addDatabaseErrorOnAddSymbolPropagates() = runTest {
        coEvery { repo.getSymbolsForPattern(any()) } returns Result.Success(emptyList())
        coEvery { repo.addSymbol(any()) } returns Result.Error(AppError.DatabaseError(RuntimeException("db")))

        val result = service.add(params())

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.DatabaseError)
    }
}