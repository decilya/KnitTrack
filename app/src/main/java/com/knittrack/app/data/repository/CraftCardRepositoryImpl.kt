package com.knittrack.app.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.data.local.CraftCardDao
import com.knittrack.app.data.mapper.toDomain
import com.knittrack.app.data.mapper.toEntity
import com.knittrack.app.domain.entity.CraftCard
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.repository.CraftCardRepository
import kotlinx.coroutines.CancellationException
import timber.log.Timber
import javax.inject.Inject

/** Карточки вещей в Room. */
class CraftCardRepositoryImpl @Inject constructor(
    private val dao: CraftCardDao
) : CraftCardRepository {

    override suspend fun getCard(projectId: ProjectId): Result<CraftCard> = try {
        Result.Success(dao.getCard(projectId.value)?.toDomain() ?: CraftCard())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "getCard projectId=%d failed", projectId.value)
        Result.Error(AppError.DatabaseError(e))
    }

    override suspend fun saveCard(projectId: ProjectId, card: CraftCard): Result<Unit> = try {
        dao.replaceCard(card.toEntity(projectId.value))
        Result.Success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: SQLiteConstraintException) {
        // Величины проверены в Domain, поэтому нарушен может быть только внешний ключ: проекта уже нет.
        Timber.w(e, "saveCard projectId=%d: no project", projectId.value)
        Result.Error(AppError.NotFoundError(ErrorCode.PROJECT_NOT_FOUND, "id=${projectId.value}"))
    } catch (e: Exception) {
        Timber.e(e, "saveCard projectId=%d failed", projectId.value)
        Result.Error(AppError.DatabaseError(e))
    }
}
