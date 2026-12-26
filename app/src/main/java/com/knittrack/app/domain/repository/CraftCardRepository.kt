package com.knittrack.app.domain.repository

import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.CraftCard
import com.knittrack.app.domain.entity.ProjectId

/** Карточки вещей: не больше одной на проект. */
interface CraftCardRepository {
    /** Карточка проекта; пустая, если её не заполняли. */
    suspend fun getCard(projectId: ProjectId): Result<CraftCard>

    /** Сохраняет карточку целиком вместо прежней. */
    suspend fun saveCard(projectId: ProjectId, card: CraftCard): Result<Unit>
}
