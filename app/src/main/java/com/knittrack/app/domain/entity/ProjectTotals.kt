package com.knittrack.app.domain.entity

/**
 * Накопленные итоги проекта и цель.
 *
 * @property time Общее затраченное время.
 * @property rows Связано рядов: сумма сохранённых сессий и поправка.
 * @property targetRows Целевое число рядов; null — цели нет.
 * @property rowCorrection Поправка к сумме сессий: распустили ряды или начали считать с середины.
 * @property repeat Через сколько рядов повторяется узор; null — повтор не считают.
 */
data class ProjectTotals(
    val time: Duration = Duration.ZERO,
    val rows: RowCount = RowCount.ZERO,
    val targetRows: RowCount? = null,
    val rowCorrection: Int = 0,
    val repeat: RowRepeat? = null
) {
    /** Рядов до цели, ноль — цель достигнута; null — цели нет, как и при цели в ноль рядов. */
    val rowsLeft: RowCount? get() = targetRows?.takeIf { it != RowCount.ZERO }
        ?.let { RowCount.createOrDefault(it.value - rows.value) }
}
