package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.domain.model.OperationSpan
import com.knittrack.app.domain.model.UpdatePatternOperationParams
import com.knittrack.app.domain.repository.PatternRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Тесты для [UpdatePatternOperationUseCase].
 * Покрывают сценарии успешного обновления, ошибки легенды и пересечений.
 */
class UpdatePatternOperationUseCaseTest : BaseTest() {

    private val patternRepository: PatternRepository = mockk()
    private val useCase = UpdatePatternOperationUseCase(
        patternRepository,
        PatternOperationCheck(patternRepository),
        coroutineRule.testDispatcher
    )

    private fun symbol(code: String = "K", span: Span = Span.ONE): Symbol = Symbol(
        code = code,
        displayName = "Лицевая",
        textGlyph = "V",
        category = SymbolCategory.STANDARD,
        defaultColumnSpan = span
    )

    private fun pattern(legend: Set<Symbol> = setOf(symbol())): Pattern = Pattern(
        id = PatternId.create(1L),
        name = PatternName.create("Схема"),
        reading = PatternReading(
            technique = Technique.KNITTING,
            direction = PatternDirection.LTR,
            isReversible = false
        ),
        content = PatternContent(
            legend = legend,
            rows = listOf(PatternRow(PatternRowId.create(10L), RowNumber.ONE))
        )
    )

    private fun params(
        columnStart: Int = 0, 
        sym: Symbol = symbol(),
        columnSpanOverride: Span? = null,
        rowSpanOverride: Span? = null
    ): UpdatePatternOperationParams =
        UpdatePatternOperationParams(
            patternId = PatternId.create(1L),
            rowId = PatternRowId.create(10L),
            columnStart = ColumnStart.create(columnStart),
            symbol = sym,
            columnSpanOverride = columnSpanOverride,
            rowSpanOverride = rowSpanOverride
        )

    /** Успешное изменение возвращает операцию. */
    @Test
    fun updateSuccessReturnsUpdatedOperation() = runTest {
        coEvery { patternRepository.getPatternById(any()) } returns Result.Success(pattern())
        coEvery { patternRepository.getOperationSpansForRow(any()) } returns Result.Success(emptyList())
        coEvery { patternRepository.updateOperation(any()) } returns Result.Success(Unit)

        val result = useCase(params())

        assertTrue(result is Result.Success)
    }

    /** Символ вне легенды отклоняется. */
    @Test
    fun updateWithSymbolNotInLegendReturnsValidationError() = runTest {
        coEvery { patternRepository.getPatternById(any()) } returns Result.Success(pattern(legend = emptySet()))

        val result = useCase(params())

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.ValidationError)
    }

    /** Расширение на занятую колонку отклоняется. */
    @Test
    fun updateCreatingOverlapWithAnotherColumnReturnsValidationError() = runTest {
        coEvery { patternRepository.getPatternById(any()) } returns Result.Success(pattern())
        // Существующая операция на колонке 1 (соседняя)
        coEvery { patternRepository.getOperationSpansForRow(any()) } returns
            Result.Success(listOf(OperationSpan(ColumnStart.create(1), Span.ONE)))

        // Пытаемся обновить операцию на колонке 0, но расширяем до span 2 (заденет колонку 1)
        val result = useCase(params(columnStart = 0, columnSpanOverride = Span.create(2)))

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.ValidationError)
    }

    /** Операция не пересекается сама с собой. */
    @Test
    fun updateOverlapWithSelfIsIgnored() = runTest {
        coEvery { patternRepository.getPatternById(any()) } returns Result.Success(pattern())
        // Существующая операция на колонке 0 (это мы ее обновляем)
        coEvery { patternRepository.getOperationSpansForRow(any()) } returns
            Result.Success(listOf(OperationSpan(ColumnStart.create(0), Span.ONE)))
        coEvery { patternRepository.updateOperation(any()) } returns Result.Success(Unit)

        // Обновляем операцию на колонке 0, меняем символ, но не создаем новых пересечений
        val result = useCase(params(columnStart = 0))

        assertTrue(result is Result.Success)
    }

    /** Отсутствующая операция даёт «не найдено». */
    @Test
    fun updatePropagatingNotFoundErrorWhenOperationMissing() = runTest {
        coEvery { patternRepository.getPatternById(any()) } returns Result.Success(pattern())
        coEvery { patternRepository.getOperationSpansForRow(any()) } returns Result.Success(emptyList())
        coEvery { patternRepository.updateOperation(any()) } returns Result.Error(AppError.NotFoundError(ErrorCode.PROJECT_NOT_FOUND, "нет"))

        val result = useCase(params())

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.NotFoundError)
    }

    /** Более широкий символ на свободном месте принимается. */
    @Test
    fun updateWithLargerSpanNoOverlapReturnsSuccess() = runTest {
        coEvery { patternRepository.getPatternById(any()) } returns Result.Success(pattern())
        // Соседняя операция на колонке 5
        coEvery { patternRepository.getOperationSpansForRow(any()) } returns
            Result.Success(listOf(OperationSpan(ColumnStart.create(5), Span.ONE)))
        coEvery { patternRepository.updateOperation(any()) } returns Result.Success(Unit)

        // Обновляем операцию на колонке 0, расширяем до span 2 (0 и 1). До 5 не достает.
        val result = useCase(params(columnStart = 0, columnSpanOverride = Span.create(2)))

        assertTrue(result is Result.Success)
    }

    /** Раппорт, которого нет в схеме, отклоняется так же, как при добавлении. */
    @Test
    fun updateWithUnknownRepeatIsRejected() = runTest {
        coEvery { patternRepository.getPatternById(any()) } returns Result.Success(pattern())
        coEvery { patternRepository.getOperationSpansForRow(any()) } returns Result.Success(emptyList())

        val outcome = useCase(params().copy(repeatCode = "НЕТ"))

        assertEquals(ErrorCode.REPEAT_NOT_FOUND_IN_SCHEMA, (outcome as Result.Error).error.code)
    }
}
