package com.knittrack.app.domain.service

import com.knittrack.app.core.common.ErrorCode

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import com.knittrack.app.domain.repository.PatternRepository
import javax.inject.Inject

/** Добавляет в легенду схемы символ пользователя; системные символы здесь не создаются. */
class AddSymbolService @Inject constructor(
    private val patternRepository: PatternRepository
) {

    /** @return Сохранённый символ; [ErrorCode.SYMBOL_ALREADY_EXISTS], если код в схеме занят. */
    suspend fun add(params: AddSymbolParams): Result<Symbol> =
        patternRepository.getSymbolsForPattern(params.patternId).flatMap { legend ->
            if (legend.any { it.code == params.code }) {
                Result.Error(AppError.ValidationError(ErrorCode.SYMBOL_ALREADY_EXISTS, "code=${params.code}"))
            } else {
                val symbol = params.toSymbol()
                patternRepository.addSymbol(symbol).map { symbol }
            }
        }

    private fun AddSymbolParams.toSymbol() = Symbol(
        code = code,
        ownerPatternId = patternId,
        displayName = displayName,
        textGlyph = textGlyph,
        category = SymbolCategory.CUSTOM,
        defaultColumnSpan = defaultColumnSpan
    )
}
