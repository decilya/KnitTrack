package com.knittrack.app.domain.entity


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
     * Ряд схемы после сдвига на [delta] рядов. Схема повторяется: за последним
     * рядом идёт первый, поэтому шаги вперёд и назад всегда отменяют друг друга.
     *
     * @param rows Ряды схемы по порядку.
     * @param knittedRows Рядов в проекте после сдвига: при нуле шаг назад с
     *   первого ряда возвращает к неначатой схеме, а не к концу повтора.
     * @return null, если по схеме ещё не начинали или в ней нет рядов.
     */
    fun rowAfterMove(rows: List<PatternRow>, delta: Int, knittedRows: RowCount): PatternRowId? {
        val current = rows.indexOfFirst { it.id == currentPatternRowId }
        val target = current + delta
        val isBeforeStart = target < 0 && (current < 0 || knittedRows == RowCount.ZERO)
        return if (rows.isEmpty() || isBeforeStart) null else rows[target.mod(rows.size)].id
    }
}
