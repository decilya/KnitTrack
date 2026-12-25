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
)
