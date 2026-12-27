package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.model.UpdatePatternOperationParams
import com.knittrack.app.domain.repository.PatternRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/** Меняет символ, размер, цвет и раппорт операции; её место в ряду остаётся прежним. */
class UpdatePatternOperationUseCase @Inject constructor(
    private val patternRepository: PatternRepository,
    private val operationCheck: PatternOperationCheck,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<UpdatePatternOperationParams, PatternOperation>(dispatcher) {

    /** @return Сохранённая операция или ошибка проверки [PatternOperationCheck] либо записи. */
    override suspend fun execute(params: UpdatePatternOperationParams): Result<PatternOperation> =
        operationCheck.check(params.patternId, params.toOperation(), replaced = params.columnStart)
            .flatMap { operation -> patternRepository.updateOperation(operation).map { operation } }

    private fun UpdatePatternOperationParams.toOperation() = PatternOperation(
        patternRowId = rowId,
        columnStart = columnStart,
        symbol = symbol,
        backSymbol = backSymbol,
        colorHex = colorHex,
        columnSpanOverride = columnSpanOverride,
        rowSpanOverride = rowSpanOverride,
        repeatCode = repeatCode
    )
}
