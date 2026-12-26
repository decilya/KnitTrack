package com.knittrack.app.domain.service

import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.StitchCount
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
 * Параметры для отметки следующего ряда схемы как связанного.
 *
 * «Следующий» определяется в [NextRowService.markNextRow]: если у проекта
 * ещё нет текущего ряда — берётся первый ряд схемы, иначе — ряд с rowNumber
 * на единицу больше текущего.
 *
 * @property projectId Идентификатор проекта.
 */
data class MarkNextRowParams(
    val projectId: ProjectId
)

/**
 * Параметры для обновления счетчика петель.
 */
data class UpdateStitchParams(
    val projectId: ProjectId,
    val newStitch: StitchCount
)
