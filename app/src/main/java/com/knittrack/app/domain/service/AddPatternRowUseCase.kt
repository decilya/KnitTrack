package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.repository.PatternRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/** Добавляет в конец схемы пустой ряд, пока их не больше [PatternContent.MAX_ROWS]. */
class AddPatternRowUseCase @Inject constructor(
    private val patternRepository: PatternRepository,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<PatternId, Unit>(dispatcher) {

    override suspend fun execute(params: PatternId): Result<Unit> =
        patternRepository.getRowCount(params).flatMap { rowCount ->
            if (rowCount < PatternContent.MAX_ROWS) {
                patternRepository.addRow(params)
            } else {
                Result.Error(AppError.ValidationError(ErrorCode.INVALID_ROW_COUNT, "total=$rowCount"))
            }
        }
}
