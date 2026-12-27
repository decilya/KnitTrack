package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.repository.PatternRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/** Удаляет ряд схемы, если он ей принадлежит; прогресс проектов на нём сбрасывает [PatternRepository.deleteRow]. */
class DeletePatternRowUseCase @Inject constructor(
    private val patternRepository: PatternRepository,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<DeletePatternRowParams, Unit>(dispatcher) {

    override suspend fun execute(params: DeletePatternRowParams): Result<Unit> =
        patternRepository.existsRow(params.patternId, params.rowId).flatMap { exists ->
            if (exists) {
                patternRepository.deleteRow(params.rowId)
            } else {
                Result.Error(AppError.NotFoundError(ErrorCode.ROW_NOT_FOUND, "id=${params.rowId.value}"))
            }
        }
}
