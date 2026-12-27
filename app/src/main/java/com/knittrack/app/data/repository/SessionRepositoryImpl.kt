package com.knittrack.app.data.repository

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.core.common.TimeProvider
import com.knittrack.app.data.local.SessionDao
import com.knittrack.app.data.local.entity.SessionEntity
import com.knittrack.app.data.mapper.toDomain
import com.knittrack.app.data.mapper.toEntity
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.entity.SessionId
import com.knittrack.app.domain.repository.SessionRepository
import javax.inject.Inject

/** Сессии вязания в Room; вместе с сессией меняются итоги проекта. */
class SessionRepositoryImpl @Inject constructor(
    private val sessionDao: SessionDao,
    private val timeProvider: TimeProvider
) : SessionRepository {

    override suspend fun getSessionsByProjectId(projectId: ProjectId): Result<List<Session>> =
        databaseCall("getSessionsByProjectId ${projectId.value}") {
            Result.Success(sessionDao.getSessionsByProjectId(projectId.value).map { it.toDomain() })
        }

    override suspend fun addSessionAtomically(session: Session): Result<SessionId> {
        val projectId = session.projectId.value
        val noProject = AppError.NotFoundError(ErrorCode.PROJECT_NOT_FOUND, "id=$projectId")
        return databaseCall("addSessionAtomically projectId=$projectId", conflict = noProject) {
            Result.Success(SessionId.create(sessionDao.insertSessionAndProjectTotals(session.toChangedEntity())))
        }
    }

    override suspend fun updateSession(session: Session): Result<Unit> =
        changeExisting("updateSession ${session.id.value}", notFound(session.id)) {
            sessionDao.updateSessionAndProjectTotals(session.toChangedEntity())
        }

    override suspend fun deleteSession(id: SessionId): Result<Unit> =
        changeExisting("deleteSession ${id.value}", notFound(id)) {
            sessionDao.deleteSessionAndProjectTotals(id.value, timeProvider.currentTimeMillis())
        }

    override suspend fun countSessions(): Result<Int> =
        databaseCall("countSessions") { Result.Success(sessionDao.countSessions()) }

    private fun Session.toChangedEntity(): SessionEntity =
        toEntity().copy(updatedAt = timeProvider.currentTimeMillis(), syncStatus = SyncStatus.PENDING.name)

    private fun notFound(id: SessionId) = AppError.NotFoundError(ErrorCode.SESSION_NOT_FOUND, "id=${id.value}")
}
