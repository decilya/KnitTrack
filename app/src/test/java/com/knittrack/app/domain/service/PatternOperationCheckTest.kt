package com.knittrack.app.domain.service

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.domain.model.OperationSpan
import com.knittrack.app.domain.repository.PatternRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Правила, по которым операция может встать в ряд: общие для добавления и изменения. */
class PatternOperationCheckTest {

    private val patternId = PatternId.create(1L)
    private val repository: PatternRepository = mockk()
    private val check = PatternOperationCheck(repository)

    private fun symbol(width: Int = 1) = Symbol(
        code = "K", displayName = "Лицевая", textGlyph = "V",
        category = SymbolCategory.STANDARD, defaultColumnSpan = Span.create(width)
    )

    private fun operation(column: Int = 0, width: Int? = null, repeatCode: String? = null) = PatternOperation(
        patternRowId = PatternRowId.create(10L), columnStart = ColumnStart.create(column), symbol = symbol(),
        columnSpanOverride = width?.let(Span::create), repeatCode = repeatCode
    )

    private fun span(column: Int, width: Int) = OperationSpan(ColumnStart.create(column), Span.create(width))

    /** Схема с легендой [legend], в ряду которой заняты [occupied]. */
    private fun givenPattern(legend: Set<Symbol> = setOf(symbol()), occupied: List<OperationSpan> = emptyList()) {
        val pattern = Pattern(
            id = patternId,
            name = PatternName.create("Схема"),
            reading = PatternReading(Technique.KNITTING, PatternDirection.LTR, isReversible = false),
            content = PatternContent(legend = legend)
        )
        coEvery { repository.getPatternById(patternId) } returns Result.Success(pattern)
        coEvery { repository.getOperationSpansForRow(any()) } returns Result.Success(occupied)
    }

    private fun Result<PatternOperation>.errorCode(): ErrorCode? = (this as? Result.Error)?.error?.code

    /** Символ не из легенды и раппорт не из схемы отклоняются. */
    @Test
    fun unknownSymbolAndRepeatAreRejected() = runTest {
        givenPattern()
        assertEquals(ErrorCode.REPEAT_NOT_FOUND_IN_SCHEMA, check.check(patternId, operation(repeatCode = "НЕТ")).errorCode())

        givenPattern(legend = emptySet())
        assertEquals(ErrorCode.SYMBOL_NOT_IN_LEGEND, check.check(patternId, operation()).errorCode())
    }

    /** Занятые колонки отклоняются и при частичном наложении; вплотную встать можно. */
    @Test
    fun occupiedColumnsAreRejected() = runTest {
        givenPattern(occupied = listOf(span(column = 2, width = 3)))

        val rejected = (0..6).filter { column ->
            check.check(patternId, operation(column, width = 2)).errorCode() == ErrorCode.PATTERN_OVERLAP
        }

        assertEquals(listOf(1, 2, 3, 4), rejected)
    }

    /** Заменяемая операция сама себе не мешает, а соседняя мешает. */
    @Test
    fun replacedOperationConflictsOnlyWithNeighbours() = runTest {
        givenPattern(occupied = listOf(span(column = 0, width = 1), span(column = 2, width = 1)))

        val codes = listOf(2, 3).map { width ->
            check.check(patternId, operation(width = width), replaced = ColumnStart.create(0)).errorCode()
        }

        assertEquals(listOf(null, ErrorCode.PATTERN_OVERLAP), codes)
    }

    /** Символ берётся из легенды: по устаревшей ширине с экрана наложение было бы пропущено. */
    @Test
    fun legendSymbolReplacesStaleOne() = runTest {
        givenPattern(legend = setOf(symbol(width = 3)))
        assertEquals(Result.Success(operation().copy(symbol = symbol(width = 3))), check.check(patternId, operation()))

        givenPattern(legend = setOf(symbol(width = 3)), occupied = listOf(span(column = 2, width = 1)))
        assertEquals(ErrorCode.PATTERN_OVERLAP, check.check(patternId, operation()).errorCode())
    }

    /** Сбой чтения схемы и занятых колонок доходит до вызывающего. */
    @Test
    fun readFailureIsReturned() = runTest {
        val failure = Result.Error(AppError.DatabaseError(IllegalStateException("db")))
        givenPattern()
        coEvery { repository.getOperationSpansForRow(any()) } returns failure
        assertEquals(failure, check.check(patternId, operation()))

        coEvery { repository.getPatternById(patternId) } returns failure
        assertEquals(failure, check.check(patternId, operation()))
    }
}
