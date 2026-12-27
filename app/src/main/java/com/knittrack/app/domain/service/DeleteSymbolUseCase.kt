package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.repository.PatternRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/** Удаляет символ пользователя из легенды схемы; системные символы удалить нельзя. */
class DeleteSymbolUseCase @Inject constructor(
    private val patternRepository: PatternRepository,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<DeleteSymbolParams, Unit>(dispatcher) {

    override suspend fun execute(params: DeleteSymbolParams): Result<Unit> =
        patternRepository.getSymbolsForPattern(params.patternId).flatMap { legend ->
            val symbol = legend.firstOrNull { it.code == params.code }
            when {
                symbol == null -> Result.Error(
                    AppError.NotFoundError(ErrorCode.SYMBOL_NOT_FOUND, "code=${params.code}")
                )
                symbol.ownerPatternId != params.patternId -> Result.Error(
                    AppError.ValidationError(ErrorCode.SYMBOL_SYSTEM_DELETE_FORBIDDEN, "code=${params.code}")
                )
                else -> patternRepository.deleteSymbol(params.patternId, params.code)
            }
        }
}
