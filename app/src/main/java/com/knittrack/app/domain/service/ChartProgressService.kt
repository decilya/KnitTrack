package com.knittrack.app.domain.service

import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.KnittingProgress
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.StitchCount
import com.knittrack.app.domain.repository.PatternRepository
import javax.inject.Inject

/** Находит место в схеме после того, как изменился счётчик рядов. */
class ChartProgressService @Inject constructor(private val patternRepository: PatternRepository) {

    /**
     * Прогресс после сдвига на [delta] рядов; петли начинаются заново. Без схемы и без сдвига не меняется.
     *
     * @param knittedRows Сколько рядов в проекте после сдвига.
     */
    suspend fun afterMove(progress: KnittingProgress, delta: Int, knittedRows: RowCount): Result<KnittingProgress> {
        val patternId = progress.patternId
        if (patternId == null || delta == 0) return Result.Success(progress)
        return patternRepository.getPatternById(patternId).map { pattern ->
            progress.copy(
                currentPatternRowId = progress.rowAfterMove(pattern.content.rows, delta, knittedRows),
                currentStitch = StitchCount.ZERO
            )
        }
    }
}
