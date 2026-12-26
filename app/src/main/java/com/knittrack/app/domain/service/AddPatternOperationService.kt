package com.knittrack.app.domain.service

import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.model.AddPatternOperationParams
import com.knittrack.app.domain.repository.PatternRepository
import javax.inject.Inject

/** Добавляет операцию в ряд схемы. */
class AddPatternOperationService @Inject constructor(
    private val patternRepository: PatternRepository,
    private val operationCheck: PatternOperationCheck
) {

    /** @return Сохранённая операция или ошибка проверки [PatternOperationCheck] либо записи. */
    suspend fun add(params: AddPatternOperationParams): Result<PatternOperation> =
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
