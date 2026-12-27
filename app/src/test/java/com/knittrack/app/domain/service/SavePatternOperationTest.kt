package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import com.knittrack.app.domain.model.AddPatternOperationParams
import com.knittrack.app.domain.model.UpdatePatternOperationParams
import com.knittrack.app.domain.repository.PatternRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Добавление и изменение операции: сохраняется то, что вернула [PatternOperationCheck]. */
class SavePatternOperationTest : BaseTest() {

    private val patternId = PatternId.create(1L)
    private val row = PatternRow(PatternRowId.create(10L), RowNumber.ONE)
    private val column = ColumnStart.create(4)
    private val symbol = Symbol(code = "K", displayName = "Лицевая", textGlyph = "V", category = SymbolCategory.STANDARD)
    private val requested = PatternOperation(
        patternRowId = row.id, columnStart = column, symbol = symbol,
        columnSpanOverride = Span.create(2), rowSpanOverride = Span.create(3)
    )
    private val checked = requested.copy(symbol = symbol.copy(displayName = "Из легенды"))

    private val repository: PatternRepository = mockk()
    private val check: PatternOperationCheck = mockk()
    private val addOperation = AddPatternOperationUseCase(repository, check, coroutineRule.testDispatcher)
    private val updateOperation = UpdatePatternOperationUseCase(repository, check, coroutineRule.testDispatcher)

    private suspend fun add() = addOperation(
        AddPatternOperationParams(
            patternId = patternId, row = row, columnStart = column, symbol = symbol,
            columnSpanOverride = Span.create(2), rowSpanOverride = Span.create(3)
        )
    )

    private suspend fun update() = updateOperation(
        UpdatePatternOperationParams(
            patternId = patternId, rowId = row.id, columnStart = column, symbol = symbol,
            columnSpanOverride = Span.create(2), rowSpanOverride = Span.create(3)
        )
    )

    /** Проверенная операция сохраняется; изменяемая проверяется как замена самой себя. */
    @Test
    fun checkedOperationIsSaved() = runTest {
        coEvery { check.check(patternId, requested) } returns Result.Success(checked)
        coEvery { check.check(patternId, requested, replaced = column) } returns Result.Success(checked)
        coEvery { repository.addOperation(checked) } returns Result.Success(Unit)
        coEvery { repository.updateOperation(checked) } returns Result.Success(Unit)

        assertEquals("добавление", Result.Success(checked), add())
        assertEquals("изменение", Result.Success(checked), update())
        coVerify(exactly = 1) { check.check(patternId, requested, replaced = column) }
    }

    /** Отклонённая операция в базу не попадает. */
    @Test
    fun rejectedOperationIsNotSaved() = runTest {
        val rejection = Result.Error(AppError.ValidationError(ErrorCode.PATTERN_OVERLAP))
        coEvery { check.check(any(), any(), any()) } returns rejection

        assertEquals("добавление", rejection, add())
        assertEquals("изменение", rejection, update())
        coVerify(exactly = 0) { repository.addOperation(any()) }
        coVerify(exactly = 0) { repository.updateOperation(any()) }
    }

    /** Сбой записи доходит до вызывающего. */
    @Test
    fun saveFailureIsReturned() = runTest {
        val failure = Result.Error(AppError.DatabaseError(IllegalStateException("db")))
        coEvery { check.check(any(), any(), any()) } returns Result.Success(checked)
        coEvery { repository.addOperation(any()) } returns failure
        coEvery { repository.updateOperation(any()) } returns failure

        assertEquals("добавление", failure, add())
        assertEquals("изменение", failure, update())
    }
}
