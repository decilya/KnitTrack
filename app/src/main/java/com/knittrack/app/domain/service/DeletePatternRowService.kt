package com.knittrack.app.domain.service

import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.repository.PatternRepository
import javax.inject.Inject

/**
 * Сервис удаления ряда из схемы (7f-D-2).
 *
 * Проверяет, что ряд принадлежит схеме, затем делегирует удаление.
 * Сброс прогресса проектов, стоящих на этом ряду, выполняется атомарно
 * в [PatternRepository.deleteRow].
 */
class DeletePatternRowService @Inject constructor(
    private val patternRepository: PatternRepository
) {
    /** Удаляет ряд схемы. */
    suspend fun delete(params: DeletePatternRowParams): Result<Unit> =
        when (val patternResult = patternRepository.getPatternById(params.patternId)) {
            is Result.Error -> patternResult
            is Result.Success -> deleteRowFromPattern(patternResult.data, params)
        }

    private suspend fun deleteRowFromPattern(
        pattern: Pattern,
        params: DeletePatternRowParams
    ): Result<Unit> {
        val rowExists = pattern.content.rows.any { it.id == params.rowId }
        return if (!rowExists) {
            Result.Error(
                AppError.NotFoundError(
                    ErrorCode.ROW_NOT_FOUND,
                    "id=${params.rowId.value}"
                )
            )
        } else {
            patternRepository.deleteRow(params.rowId)
        }
    }
}
