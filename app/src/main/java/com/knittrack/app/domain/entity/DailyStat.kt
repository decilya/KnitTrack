package com.knittrack.app.domain.entity

import java.time.LocalDate

/**
 * Сколько связано за один день по часам пользователя.
 *
 * @property sessions Сессии этого дня, сначала новые.
 */
data class DailyStat(
    val day: LocalDate,
    val sessions: List<Session>
) {
    /** Время всех сессий дня. */
    val time: Duration get() = Duration.create(sessions.sumOf { it.durationSeconds.seconds })

    /** Ряды всех сессий дня. */
    val rows: RowCount get() = RowCount.create(sessions.sumOf { it.rowCount.value })
}
