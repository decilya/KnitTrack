package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import com.knittrack.app.domain.repository.PatternRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/** Добавляет в легенду схемы символ пользователя; системные символы здесь не создаются. */
class AddSymbolUseCase @Inject constructor(
    private val patternRepository: PatternRepository,
    private val uuids: UuidGenerator,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<AddSymbolParams, Symbol>(dispatcher) {

    /** @return Сохранённый символ. Код ему даёт приложение: он уникален на все схемы, и придумывать его пользователю незачем. */
    override suspend fun execute(params: AddSymbolParams): Result<Symbol> {
        val symbol = params.toSymbol()
        return patternRepository.addSymbol(symbol).map { symbol }
    }

    private fun AddSymbolParams.toSymbol() = Symbol(
        code = uuids.next(),
        ownerPatternId = patternId,
        displayName = displayName,
        textGlyph = textGlyph,
        category = SymbolCategory.CUSTOM,
        defaultColumnSpan = defaultColumnSpan
    )
}
