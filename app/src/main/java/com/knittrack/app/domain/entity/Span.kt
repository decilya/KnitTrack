package com.knittrack.app.domain.entity

/**
 * Длина (span) операции в колонках или рядах.
 *
 * Защищает инвариант: значение от 1 до [MAX]. Span = 0 бессмыслен (операция
 * занимает 0 колонок/рядов), а сетку под огромное число не нарисовать. Используется в [Symbol] (defaultColumnSpan,
 * defaultRowSpan) и [PatternOperation] (columnSpanOverride, rowSpanOverride).
 */
@JvmInline
value class Span private constructor(val value: Int) {

    /** Фабричные функции и константы [Span]. */
    companion object {
        /** Минимальный span (одна колонка/ряд). */
        val ONE = Span(1)

        /** Максимальный span: шире и выше петель не бывает. */
        const val MAX = 100

        /**
         * Создает [Span] или бросает IllegalArgumentException.
         *
         * @param value Длина в колонках/рядах.
         * @throws IllegalArgumentException Если значение вне 1..[MAX].
         */
        fun create(value: Int): Span {
            require(value in 1..MAX) { "Span должен быть от 1 до $MAX" }
            return Span(value)
        }

        /**
         * Создает [Span] или возвращает null при невалидном значении.
         *
         * @param value Длина в колонках/рядах.
         * @return [Span] или null.
         */
        fun createOrNull(value: Int): Span? =
            if (value in 1..MAX) Span(value) else null

        /**
         * Создает [Span] или возвращает [ONE] при невалидном значении.
         *
         * @param value Длина в колонках/рядах.
         * @return [Span] или [ONE].
         */
        fun createOrDefault(value: Int): Span =
            if (value in 1..MAX) Span(value) else ONE
    }
}
