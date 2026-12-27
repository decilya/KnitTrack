package com.knittrack.app.domain.entity

/**
 * Длительность в секундах.
 *
 * Value Object гарантирует неотрицательность: компилятор запрещает
 * создать [Duration] из произвольного Long — только через [create]
 * или [createOrNull]. Это исключает ошибки вида
 * `durationSeconds = -100` на уровне типа.
 *
 * @property seconds Количество секунд (≥ 0).
 */
@JvmInline
value class Duration private constructor(val seconds: Long) {

    /** Столько не вяжут без перерыва: таймер, скорее всего, забыли выключить. */
    val looksForgotten: Boolean get() = seconds > FORGOTTEN_AFTER_SECONDS

    /** Полных часов. */
    val wholeHours: Long get() = seconds / SECONDS_IN_HOUR

    /** Минут сверх полных часов. */
    val minutesOfHour: Long get() = seconds % SECONDS_IN_HOUR / SECONDS_IN_MINUTE

    /** Когда закончится отрезок, начатый в [startTimestamp] (миллисекунды). */
    fun endAfter(startTimestamp: Long): Long = startTimestamp + seconds * MILLIS_IN_SECOND

    /** Фабричные функции и константы [Duration]. */
    companion object {
        private const val MILLIS_IN_SECOND = 1_000L
        private const val SECONDS_IN_MINUTE = 60L
        private const val SECONDS_IN_HOUR = 60 * SECONDS_IN_MINUTE
        private const val FORGOTTEN_AFTER_SECONDS = 4 * SECONDS_IN_HOUR

        /** Нулевая длительность. */
        val ZERO: Duration = Duration(0L)

        /**
         * Создаёт [Duration] из секунд.
         *
         * @throws IllegalArgumentException Если [seconds] отрицательный.
         */
        fun create(seconds: Long): Duration {
            require(seconds >= 0L) { "Длительность не может быть отрицательной" }
            return Duration(seconds)
        }

        /**
         * Безопасно создаёт [Duration] из секунд.
         *
         * @return [Duration] или null, если [seconds] отрицательный.
         */
        fun createOrNull(seconds: Long): Duration? =
            if (seconds >= 0L) Duration(seconds) else null

        /**
         * Создаёт [Duration] из часов и минут.
         *
         * @throws IllegalArgumentException Если получилось отрицательное время.
         */
        fun of(hours: Long, minutes: Long): Duration = create(hours * SECONDS_IN_HOUR + minutes * SECONDS_IN_MINUTE)
    }
}
