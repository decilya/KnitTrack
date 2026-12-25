package com.knittrack.app.domain.entity

/**
 * Накопленные итоги проекта и цель.
 *
 * @property time Общее затраченное время.
 * @property rows Связано рядов по сохранённым сессиям.
 * @property targetRows Целевое число рядов; null — цели нет.
 */
data class ProjectTotals(
    val time: Duration = Duration.ZERO,
    val rows: RowCount = RowCount.ZERO,
    val targetRows: RowCount? = null
)
