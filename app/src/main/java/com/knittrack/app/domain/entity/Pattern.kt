package com.knittrack.app.domain.entity

import androidx.annotation.Keep

/**
 * Схема вязания. Чтение, фон и содержимое — объекты-значения со своими
 * инвариантами. Fork — не метод агрегата, а отдельный сервис.
 *
 * @property id Идентификатор схемы.
 * @property name Название схемы.
 * @property reading Техника и направление чтения.
 * @property background Фон под схемой.
 * @property content Ряды, раппорты и легенда.
 * @property uuid Устойчивый ключ схемы; null — схема ещё не сохранена или
 *   пришла из бэкапа до версии 1.4.
 */
@Keep
data class Pattern(
    val id: PatternId,
    val name: PatternName,
    val reading: PatternReading,
    val background: PatternBackground = PatternBackground(),
    val content: PatternContent = PatternContent(),
    val uuid: PatternUuid? = null
) {
    /**
     * Направление чтения ряда: у [PatternDirection.ALTERNATING] зависит от
     * чётности порядкового номера.
     *
     * @throws IllegalArgumentException если ряда нет в схеме.
     */
    fun getDirectionForRow(row: PatternRow): PatternDirection {
        require(content.rows.isNotEmpty()) { "В схеме нет рядов" }
        return reading.direction.directionAt { content.indexOf(row) }
    }
}
