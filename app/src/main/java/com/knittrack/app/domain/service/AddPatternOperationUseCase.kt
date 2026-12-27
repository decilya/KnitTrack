package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.model.AddPatternOperationParams
import com.knittrack.app.domain.repository.PatternRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/** Добавляет операцию в ряд схемы: проверяет её по [PatternOperationCheck] и сохраняет. */
class AddPatternOperationUseCase @Inject constructor(
    private val patternRepository: PatternRepository,
    private val operationCheck: PatternOperationCheck,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<AddPatternOperationParams, PatternOperation>(dispatcher) {

    /** @return Сохранённая операция или ошибка проверки [PatternOperationCheck] либо записи. */
    override suspend fun execute(params: AddPatternOperationParams): Result<PatternOperation> =
        operationCheck.check(params.patternId, params.toOperation())
            .flatMap { operation -> patternRepository.addOperation(operation).map { operation } }

    private fun AddPatternOperationParams.toOperation() = PatternOperation(
        patternRowId = row.id,
        columnStart = columnStart,
        symbol = symbol,
        backSymbol = backSymbol,
        colorHex = colorHex,
        columnSpanOverride = columnSpanOverride,
        rowSpanOverride = rowSpanOverride,
        repeatCode = repeatCode
    )
}
