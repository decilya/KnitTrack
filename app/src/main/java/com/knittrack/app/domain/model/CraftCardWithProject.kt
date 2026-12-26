package com.knittrack.app.domain.model

import com.knittrack.app.domain.entity.CraftCard
import com.knittrack.app.domain.entity.ProjectId

/** Карточка вместе с проектом, которому она принадлежит: так она переносится в копии. */
data class CraftCardWithProject(val projectId: ProjectId, val card: CraftCard)
