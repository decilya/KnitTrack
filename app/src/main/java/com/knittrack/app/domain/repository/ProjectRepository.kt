package com.knittrack.app.domain.repository

import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.StitchCount
import kotlinx.coroutines.flow.Flow

/**
 * Контракт репозитория для работы с проектами.
 *
 * На границе репозитория — VO [ProjectId].
 * Реализация [ProjectRepositoryImpl] разворачивает его в примитив для DAO.
 */
interface ProjectRepository {
    /** Поток всех проектов. */
    fun getAllProjectsFlow(): Flow<List<Project>>

    /** Проект по id. */
    suspend fun getProjectById(id: ProjectId): Result<Project>

    /** Добавляет проект и возвращает его id. */
    suspend fun addProject(project: Project): Result<ProjectId>

    /** Удаляет проект. */
    suspend fun deleteProject(id: ProjectId): Result<Unit>

    /** Сохраняет текущий ряд и петлю. */
    suspend fun updateProjectProgress(
        projectId: ProjectId,
        currentPatternRowId: PatternRowId?,
        currentStitch: StitchCount
    ): Result<Unit>

    /**
     * Меняет схему проекта; null — отвязывает. Ряд и петля схемы сбрасываются:
     * они принадлежали прежней. Счётчик рядов проекта не меняется.
     */
    suspend fun attachPattern(projectId: ProjectId, patternId: PatternId?): Result<Unit>
}
