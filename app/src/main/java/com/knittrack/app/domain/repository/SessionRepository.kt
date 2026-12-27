package com.knittrack.app.domain.repository

import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.entity.SessionId

/**
 * Контракт репозитория для работы с сессиями вязания.
 *
 * На границе репозитория — VO ([SessionId], [ProjectId]).
 * Реализация [SessionRepositoryImpl] разворачивает их в примитивы для DAO.
 */
interface SessionRepository {
    /** Сессии проекта. */
    suspend fun getSessionsByProjectId(projectId: ProjectId): Result<List<Session>>

    /**
     * Атомарно добавляет сессию и обновляет время проекта.
     *
     * @param session Domain-модель.
     * @return [Result.Success] с [SessionId] новой сессии;
     *   [com.knittrack.app.core.common.AppError.NotFoundError], если проект не найден;
     *   [com.knittrack.app.core.common.AppError.DatabaseError] при сбое БД.
     */
    suspend fun addSessionAtomically(session: Session): Result<SessionId>

    /** Заменяет время и ряды сессии и вместе с ней итоги проекта; NotFoundError, если сессии уже нет. */
    suspend fun updateSession(session: Session): Result<Unit>

    /** Удаляет сессию и вычитает её из итогов проекта; NotFoundError, если сессии уже нет. */
    suspend fun deleteSession(id: SessionId): Result<Unit>

    /** Сколько сессий сохранено во всех проектах. */
    suspend fun countSessions(): Result<Int>
}
