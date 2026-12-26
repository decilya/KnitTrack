package com.knittrack.app.domain.entity

import androidx.annotation.Keep

/**
 * Направление чтения схемы.
 *
 * [LTR] — слева направо, [RTL] — справа налево, [ALTERNATING] — чередование по
 * чётности индекса ряда: первый ряд лицевой и читается справа налево.
 */
@Keep
enum class PatternDirection {
    /** Слева направо: изнаночные ряды. */
    LTR {
        override fun directionAt(rowIndex: () -> Int): PatternDirection = LTR
    },

    /** Справа налево: лицевые ряды. */
    RTL {
        override fun directionAt(rowIndex: () -> Int): PatternDirection = RTL
    },

    /** Чередование: ряды с чётным индексом — RTL, с нечётным — LTR. */
    ALTERNATING {
        override fun directionAt(rowIndex: () -> Int): PatternDirection =
            if (rowIndex() % 2 == 0) RTL else LTR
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
