package com.knittrack.app.domain.model

import com.knittrack.app.domain.entity.DailyStat
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.KnittingPace
import com.knittrack.app.domain.entity.RowCount

/**
 * Что уже связано и сколько ещё вязать.
 *
 * @property days Дни вязания, сначала новые.
 * @property pace Темп; null — сессий с таймером пока мало.
 * @property rowsLeft Рядов до цели; null — цели нет.
 */
data class ProjectStatistics(
    val days: List<DailyStat> = emptyList(),
    val pace: KnittingPace? = null,
    val rowsLeft: RowCount? = null
) {
    /** Сколько ещё вязать; null — не хватает темпа или цели. */
    val timeLeft: Duration? get() = rowsLeft?.let { pace?.timeFor(it) }
}
