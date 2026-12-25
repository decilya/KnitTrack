package com.knittrack.app.domain.entity

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.model.MarkResult

/**
 * Где остановилось вязание проекта.
 *
 * @property patternId Привязанная схема; null — проект без схемы.
 * @property currentPatternRowId Текущий ряд схемы; null — вязать по схеме не начинали.
 * @property currentRowNumber Номер текущего ряда (выводится из схемы при чтении).
 * @property currentStitch Текущая петля в ряду.
 */
data class KnittingProgress(
    val patternId: PatternId? = null,
    val currentPatternRowId: PatternRowId? = null,
    val currentRowNumber: RowCount = RowCount.ZERO,
    val currentStitch: StitchCount = StitchCount.ZERO
) {
    /**
     * Отмечает [row] как текущий ряд.
     *
     * @return [Result.Success] с [MarkResult]; [Result.Error], если петли
     *   заданы без ряда или у проекта нет схемы.
     */
    fun markRow(row: PatternRow): Result<MarkResult> = when {
        currentStitch.value > 0 && currentPatternRowId == null ->
            Result.Error(AppError.ValidationError(ErrorCode.STITCH_WITHOUT_ROW))
        patternId == null ->
            Result.Error(AppError.ValidationError(ErrorCode.PATTERN_NOT_ATTACHED))
        currentPatternRowId == row.id -> Result.Success(MarkResult.AlreadyExists)
        else -> Result.Success(MarkResult.Added)
    }
}
