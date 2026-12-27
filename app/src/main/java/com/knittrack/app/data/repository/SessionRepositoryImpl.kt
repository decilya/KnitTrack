package com.knittrack.app.data.repository

import com.knittrack.app.core.common.ErrorCode

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.core.common.TimeProvider
import com.knittrack.app.data.local.SessionDao
import com.knittrack.app.data.local.exceptions.ProjectNotFoundException
import com.knittrack.app.data.mapper.toDomain
import com.knittrack.app.data.mapper.toEntity
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.SessionId
import com.knittrack.app.domain.repository.SessionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import timber.log.Timber

/**
 * Реализация [SessionRepository], инкапсулирующая логику работы с [SessionDao].
 * Отвечает за преобразование Entity в Domain-модели и обработку ошибок БД.
 *
 * UPDATE-методы проверяют rows affected: 0 строк = сессия не найдена,
 * возвращаем [AppError.NotFoundError] вместо молчаливого Success.
 *
 * Все catch-блоки сначала отлавливают [CancellationException] и пробрасывают
 * её дальше: отмена корутины — не ошибка, а сигнал. Без этого
 * viewModelScope.cancel() превращался бы в DatabaseError и ломал бы
 * cleanup в finally-блоках.
 */
class SessionRepositoryImpl @Inject constructor(
    private val sessionDao: SessionDao,
    private val timeProvider: TimeProvider
) : SessionRepository {

    /**
     * Разовый запрос сессий проекта.
     *
     * @return [Result.Success] со списком или [Result.Error].
     */
    override suspend fun getSessionsByProjectId(projectId: ProjectId): Result<List<Session>> = try {
        Result.Success(sessionDao.getSessionsByProjectId(projectId.value).map { it.toDomain() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "getSessionsByProjectId projectId=%d failed", projectId.value)
        Result.Error(AppError.DatabaseError(e))
    }

    /**
     * Атомарно сохраняет сессию и инкрементит total_time проекта.
     *
     * Делегирует в [SessionDao.insertSessionAndIncrementProjectTotals]: при
     * падении на второй операции сессия тоже откатывается.
     *
     * @param session Domain-модель сессии.
     * @return [Result.Success] с id новой сессии;
     *   [AppError.NotFoundError], если проект не найден;
     *   [AppError.DatabaseError] при прочих сбоях БД.
     */
    override suspend fun addSessionAtomically(session: Session): Result<SessionId> = try {
        val entity = session.toEntity().copy(
            updatedAt = timeProvider.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING.name
        )
        val newRowId = sessionDao.insertSessionAndIncrementProjectTotals(
            session = entity,
            durationSeconds = session.durationSeconds.seconds,
            updatedAt = entity.updatedAt
        )
        Result.Success(SessionId.create(newRowId))
    } catch (e: CancellationException) {
        throw e
    } catch (e: ProjectNotFoundException) {
        Timber.e(e, "addSessionAtomically projectId=%d not found", session.projectId.value)
        Result.Error(AppError.NotFoundError(ErrorCode.PROJECT_NOT_FOUND, e.message))
    } catch (e: Exception) {
        Timber.e(e, "addSessionAtomically projectId=%d failed", session.projectId.value)
        Result.Error(AppError.DatabaseError(e))
    }

    override suspend fun updateSession(session: Session): Result<Unit> = changeExisting("updateSession") {
        sessionDao.updateSessionAndProjectTotals(
            session.toEntity().copy(
                updatedAt = timeProvider.currentTimeMillis(),
                syncStatus = SyncStatus.PENDING.name
            )
        )
    }

    override suspend fun deleteSession(id: SessionId): Result<Unit> = changeExisting("deleteSession") {
        sessionDao.deleteSessionAndProjectTotals(id.value, timeProvider.currentTimeMillis())
    }

    override suspend fun countSessions(): Result<Int> = try {
        Result.Success(sessionDao.countSessions())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "countSessions failed")
        Result.Error(AppError.DatabaseError(e))
    }

    /** Выполняет [change]; false от него значит, что сессии уже нет. */
    private suspend fun changeExisting(operation: String, change: suspend () -> Boolean): Result<Unit> = try {
        if (change()) Result.Success(Unit) else Result.Error(AppError.NotFoundError(ErrorCode.SESSION_NOT_FOUND))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "%s failed", operation)
        Result.Error(AppError.DatabaseError(e))
    }
}
