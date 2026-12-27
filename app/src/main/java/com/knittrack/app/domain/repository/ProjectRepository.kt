package com.knittrack.app.domain.repository

import com.knittrack.app.domain.model.ProjectDetails
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.RowRepeat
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

    /** Меняет название, категорию и цель; счёт и схема остаются. */
    suspend fun updateDetails(id: ProjectId, details: ProjectDetails): Result<Unit>

    /** Удаляет проект вместе с его сессиями. */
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

    /** Ставит сохранённым рядам проекта число [rows], не трогая сессии, и повтор узора; null — без повтора. */
    suspend fun setRows(projectId: ProjectId, rows: RowCount, repeat: RowRepeat?): Result<Unit>
}
