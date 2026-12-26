package com.knittrack.app.domain.service

import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.ProjectId

/**
 * Параметры для добавления нового проекта.
 *
 * @property patternId Схема, по которой вяжут; null — проект без схемы.
 */
data class AddProjectParams(
    val name: String,
    val category: Category,
    val targetRowCount: Int? = null,
    val patternId: PatternId? = null
)

/**
 * Параметры для сохранения сессии вязания.
 *
 * @property startTimestamp Начало сессии (wall clock, мс); null — таймер не запускали.
 * @property duration Время по таймеру без пауз; ноль, если считали только ряды.
 */
data class SaveSessionParams(
    val projectId: ProjectId,
    val startTimestamp: Long?,
    val duration: Duration,
    val rowCount: RowCount
)

/**
 * Изменение счётчика петель.
 *
 * @property delta На сколько петель изменить; отрицательное — убавить.
 */
data class UpdateStitchParams(
    val projectId: ProjectId,
    val delta: Int
)
