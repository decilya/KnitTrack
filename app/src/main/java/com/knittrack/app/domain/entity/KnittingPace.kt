package com.knittrack.app.domain.entity

import kotlin.math.ceil

/**
 * С какой скоростью вяжут проект.
 *
 * @property rowsPerHour Рядов в час; бывает меньше одного, например у большой шали.
 */
@JvmInline
value class KnittingPace private constructor(val rowsPerHour: Double) {

    /** Сколько времени займут [rows] рядов, с округлением вверх до минуты. */
    fun timeFor(rows: RowCount): Duration {
        val minutes = ceil(rows.value / rowsPerHour * MINUTES_IN_HOUR).toLong()
        return Duration.create(minutes * SECONDS_IN_MINUTE)
    }

    /** Расчёт темпа. */
    companion object {
        /** По меньшему числу сессий темп случаен. */
        const val MIN_SESSIONS = 3

        private const val MINUTES_IN_HOUR = 60
        private const val SECONDS_IN_MINUTE = 60L
        private const val SECONDS_IN_HOUR = 3_600.0

        /**
         * Темп по сессиям, где есть и время, и ряды: одно без другого скорости не говорит.
         *
         * @return null, если таких сессий меньше [MIN_SESSIONS].
         */
        fun of(sessions: List<Session>): KnittingPace? {
            val measured = sessions.filter { it.durationSeconds != Duration.ZERO && it.rowCount != RowCount.ZERO }
            if (measured.size < MIN_SESSIONS) return null
            val hours = measured.sumOf { it.durationSeconds.seconds } / SECONDS_IN_HOUR
            return KnittingPace(measured.sumOf { it.rowCount.value } / hours)
        }
    }
}
