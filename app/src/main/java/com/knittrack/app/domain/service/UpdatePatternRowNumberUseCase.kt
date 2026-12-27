package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.repository.PatternRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/** Переносит ряд схемы на другой номер; соседние ряды сдвигаются. */
class UpdatePatternRowNumberUseCase @Inject constructor(
    private val patternRepository: PatternRepository,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<UpdatePatternRowNumberParams, Unit>(dispatcher) {

    override suspend fun execute(params: UpdatePatternRowNumberParams): Result<Unit> =
        patternRepository.existsRow(params.patternId, params.rowId).flatMap { exists ->
            if (exists) {
                moveWithinPattern(params)
            } else {
                Result.Error(AppError.NotFoundError(ErrorCode.ROW_NOT_FOUND, "id=${params.rowId.value}"))
            }
        }

    private suspend fun moveWithinPattern(params: UpdatePatternRowNumberParams): Result<Unit> =
        patternRepository.getRowCount(params.patternId).flatMap { rowCount ->
            val target = params.newRowNumber.value
            if (target > rowCount) {
                Result.Error(
                    AppError.ValidationError(ErrorCode.ROW_NUMBER_OUT_OF_BOUNDS, "new=$target, total=$rowCount")
                )
            } else {
                patternRepository.updateRowNumber(params.patternId, params.rowId, params.newRowNumber)
            }
        }
}
