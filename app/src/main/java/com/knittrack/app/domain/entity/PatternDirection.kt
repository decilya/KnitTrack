package com.knittrack.app.domain.entity

import androidx.annotation.Keep

/**
 * Направление чтения схемы.
 *
 * [LTR] — слева направо (лицевые ряды), [RTL] — справа налево (изнаночные),
 * [ALTERNATING] — чередование по чётности индекса ряда в списке.
 */
@Keep
enum class PatternDirection {
    /** Слева направо (по умолчанию для лицевых рядов). */
    LTR {
        override fun directionAt(rowIndex: () -> Int): PatternDirection = LTR
    },

    /** Справа налево (изнаночные ряды). */
    RTL {
        override fun directionAt(rowIndex: () -> Int): PatternDirection = RTL
    },

    /** Чередование: чётные ряды — LTR, нечётные — RTL. */
    ALTERNATING {
        override fun directionAt(rowIndex: () -> Int): PatternDirection =
            if (rowIndex() % 2 == 0) LTR else RTL
    };

    /**
     * Направление чтения конкретного ряда.
     *
     * @param rowIndex Индекс ряда с нуля; вычисляется, только если от него зависит ответ.
     */
    abstract fun directionAt(rowIndex: () -> Int): PatternDirection

    /** Фабричные функции и константы [PatternDirection]. */
    companion object {
        /**
         * Безопасно восстанавливает [PatternDirection] из строкового представления.
         *
         * @param name Строковое имя направления.
         * @return Соответствующая [PatternDirection] или [LTR] при неизвестном значении.
         */
        fun fromNameOrDefault(name: String): PatternDirection =
            entries.firstOrNull { it.name == name } ?: LTR
    }
}
