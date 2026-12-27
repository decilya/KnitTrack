package com.knittrack.app.data.repository

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.data.local.CraftCardDao
import com.knittrack.app.data.mapper.toDomain
import com.knittrack.app.data.mapper.toEntity
import com.knittrack.app.domain.entity.CraftCard
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.repository.CraftCardRepository
import javax.inject.Inject

/** Карточки вещей в Room. */
class CraftCardRepositoryImpl @Inject constructor(
    private val dao: CraftCardDao
) : CraftCardRepository {

    override suspend fun getCard(projectId: ProjectId): Result<CraftCard> = databaseCall("getCard ${projectId.value}") {
        Result.Success(dao.getCard(projectId.value)?.toDomain() ?: CraftCard())
    }

    /** Величины проверены в Domain, поэтому нарушен может быть только внешний ключ: проекта уже нет. */
    override suspend fun saveCard(projectId: ProjectId, card: CraftCard): Result<Unit> {
        val noProject = AppError.NotFoundError(ErrorCode.PROJECT_NOT_FOUND, "id=${projectId.value}")
        return databaseCall("saveCard ${projectId.value}", conflict = noProject) {
            Result.Success(dao.replaceCard(card.toEntity(projectId.value)))
        }
    }
}
