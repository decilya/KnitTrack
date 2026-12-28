package com.knittrack.app.data.repository

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.core.common.TimeProvider
import com.knittrack.app.data.local.ProjectDao
import com.knittrack.app.data.local.entity.ProjectDetailsUpdate
import com.knittrack.app.data.local.entity.ProjectRowsUpdate
import com.knittrack.app.data.mapper.toDomain
import com.knittrack.app.data.mapper.toEntity
import com.knittrack.app.domain.entity.KnittingProgress
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.RowRepeat
import com.knittrack.app.domain.entity.StitchCount
import com.knittrack.app.domain.model.ProjectDetails
import com.knittrack.app.domain.repository.ProjectRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Проекты в Room; каждое изменение помечает проект несинхронизированным. */
class ProjectRepositoryImpl @Inject constructor(
    private val projectDao: ProjectDao,
    private val timeProvider: TimeProvider
) : ProjectRepository {

    override fun getAllProjectsFlow(): Flow<List<Project>> =
        projectDao.getAllProjectsFlow().map { projects -> projects.map { it.toDomain() } }

    override suspend fun getProjectById(id: ProjectId): Result<Project> = databaseCall("getProjectById ${id.value}") {
        val project = projectDao.getProjectById(id.value)?.toDomain()
        if (project == null) Result.Error(notFound(id)) else Result.Success(project)
    }

    override suspend fun addProject(project: Project): Result<ProjectId> = databaseCall("addProject") {
        val entity = project.toEntity().copy(
            updatedAt = timeProvider.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING.name
        )
        Result.Success(ProjectId.create(projectDao.insertProject(entity)))
    }

    override suspend fun updateDetails(id: ProjectId, details: ProjectDetails): Result<Unit> =
        change("updateDetails", id) { now ->
            projectDao.updateDetails(
                ProjectDetailsUpdate(
                    id = id.value,
                    name = details.name.value,
                    category = details.category.name,
                    targetRowCount = details.targetRows?.value,
                    updatedAt = now
                )
            )
        }

    override suspend fun deleteProject(id: ProjectId): Result<Unit> =
        change("deleteProject", id) { projectDao.deleteProjectById(id.value) }

    override suspend fun updateProjectProgress(
        projectId: ProjectId,
        currentPatternRowId: PatternRowId?,
        currentStitch: StitchCount
    ): Result<Unit> = change("updateProjectProgress", projectId) { now ->
        projectDao.updateProjectProgress(projectId.value, currentPatternRowId?.value, currentStitch.value, now)
    }

    override suspend fun attachPattern(projectId: ProjectId, patternId: PatternId?): Result<Unit> =
        change("attachPattern", projectId) { now ->
            projectDao.attachPattern(projectId.value, patternId?.value, now)
        }

    override suspend fun setRows(
        projectId: ProjectId,
        rows: RowCount,
        repeat: RowRepeat?,
        progress: KnittingProgress
    ): Result<Unit> = change("setRows", projectId) { now ->
        projectDao.setRowsAndProgress(
            ProjectRowsUpdate(
                projectId = projectId.value,
                rows = rows.value,
                repeatRows = repeat?.rows,
                currentPatternRowId = progress.currentPatternRowId?.value,
                currentStitch = progress.currentStitch.value
            ),
            now
        )
    }

    private inline fun change(operation: String, id: ProjectId, update: (now: Long) -> Int): Result<Unit> =
        changeExisting("$operation ${id.value}", notFound(id)) { update(timeProvider.currentTimeMillis()) }

    private fun notFound(id: ProjectId) = AppError.NotFoundError(ErrorCode.PROJECT_NOT_FOUND, "id=${id.value}")
}
