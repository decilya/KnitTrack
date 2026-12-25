package com.knittrack.app.domain.model

import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount

/**
 * Незавершённая сессия: кому принадлежит идущее время и сколько рядов набрано.
 *
 * Таймер один на приложение, а экран таймера открывается для любого проекта.
 * Без владельца время, начатое в одном проекте, сохранялось бы в тот, чей
 * экран открыт последним.
 *
 * @property projectId Проект, в котором начата сессия.
 * @property rowCount Ряды, набранные с начала сессии.
 */
data class SessionDraft(
    val projectId: ProjectId,
    val rowCount: RowCount
)
