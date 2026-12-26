package com.knittrack.app.domain.service

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.model.OperationSpan
import com.knittrack.app.domain.repository.PatternRepository
import javax.inject.Inject

/** Инварианты схемы, общие для добавления и изменения операции. */
class PatternOperationCheck @Inject constructor(
    private val patternRepository: PatternRepository
) {

    /**
     * Проверяет, что символ есть в легенде, раппорт — в схеме, а колонки свободны.
     *
     * @param replaced Колонка операции, на место которой встаёт [draft]; null — операция новая.
     * @return [draft] с символом из легенды: у присланного экраном могла устареть ширина.
     */
    suspend fun check(
        patternId: PatternId,
        draft: PatternOperation,
        replaced: ColumnStart? = null
    ): Result<PatternOperation> = patternRepository.getPatternById(patternId)
        .flatMap { pattern -> pattern.content.symbolFor(draft) }
        .map { symbol -> draft.copy(symbol = symbol) }
        .flatMap { operation -> checkColumns(operation, replaced) }

    private fun PatternContent.symbolFor(draft: PatternOperation): Result<Symbol> {
        val symbol = findSymbolByCode(draft.symbol.code)
        return when {
            symbol == null -> invalid(ErrorCode.SYMBOL_NOT_IN_LEGEND, "code=${draft.symbol.code}")
            draft.repeatCode != null && repeats.none { it.code == draft.repeatCode } ->
                invalid(ErrorCode.REPEAT_NOT_FOUND_IN_SCHEMA, "code=${draft.repeatCode}")
            else -> Result.Success(symbol)
        }
    }

    private suspend fun checkColumns(operation: PatternOperation, replaced: ColumnStart?): Result<PatternOperation> {
        val span = OperationSpan(operation.columnStart, operation.effectiveColumnSpan)
        return patternRepository.getOperationSpansForRow(operation.patternRowId).flatMap { occupied ->
            val conflict = occupied.firstOrNull { it.columnStart != replaced && it.overlapsWith(span) }
            if (conflict == null) {
                Result.Success(operation)
            } else {
                invalid(ErrorCode.PATTERN_OVERLAP, "col=${conflict.columnStart.value}")
            }
        }
    }

    private fun invalid(code: ErrorCode, details: String) = Result.Error(AppError.ValidationError(code, details))
}
