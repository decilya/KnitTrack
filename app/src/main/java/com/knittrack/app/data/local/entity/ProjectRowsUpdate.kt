package com.knittrack.app.data.local.entity

/**
 * Новый счёт рядов проекта и место в схеме: меняются только вместе.
 *
 * @property rows Сохранённые ряды проекта, без идущей сессии.
 */
data class ProjectRowsUpdate(
    val projectId: Long,
    val rows: Int,
    val repeatRows: Int?,
    val currentPatternRowId: Long?,
    val currentStitch: Int
)
