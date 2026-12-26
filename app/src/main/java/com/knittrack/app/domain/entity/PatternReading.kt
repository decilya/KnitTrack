package com.knittrack.app.domain.entity

/**
 * Как читается схема.
 *
 * @property technique Техника выполнения.
 * @property direction Направление чтения.
 * @property isReversible Двусторонняя ли схема (ЛС/ИС).
 */
data class PatternReading(
    val technique: Technique,
    val direction: PatternDirection,
    val isReversible: Boolean
) {
    /** Есть ли изнаночные ряды. Схему рисуют с лицевой стороны, поэтому петли в них вяжут наоборот. */
    val hasWrongSideRows: Boolean
        get() = technique == Technique.KNITTING && direction == PatternDirection.ALTERNATING
}
