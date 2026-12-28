package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.core.common.TimeProvider
import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.KnittingProgress
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.ProjectTotals
import com.knittrack.app.domain.entity.ProjectUuid
import com.knittrack.app.domain.entity.RecordMetadata
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.repository.ProjectRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/** Создаёт проект; имя и цель по рядам проверяют [ProjectName] и [RowCount]. */
class AddProjectService @Inject constructor(
    private val projectRepository: ProjectRepository,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher,
    private val timeProvider: TimeProvider,
    private val uuids: UuidGenerator
) : BaseUseCase<AddProjectParams, ProjectId>(dispatcher) {

    /** @return id нового проекта; [ErrorCode.INVALID_ARGUMENT] при неверном имени или цели; ошибка записи. */
    override suspend fun execute(params: AddProjectParams): Result<ProjectId> {
        val name = ProjectName.createOrNull(params.name)
        val target = params.targetRowCount?.let(RowCount::createOrNull)
        val isTargetInvalid = params.targetRowCount != null && target == null
        if (name == null || isTargetInvalid) return Result.Error(AppError.ValidationError(ErrorCode.INVALID_ARGUMENT))
        return projectRepository.addProject(newProject(name, target, params))
    }

    private fun newProject(name: ProjectName, target: RowCount?, params: AddProjectParams): Project {
        val now = timeProvider.currentTimeMillis()
        return Project(
            name = name,
            category = params.category,
            metadata = RecordMetadata(createdAt = now, updatedAt = now, syncStatus = SyncStatus.PENDING),
            progress = KnittingProgress(patternId = params.patternId),
            totals = ProjectTotals(targetRows = target),
            uuid = ProjectUuid.create(uuids.next())
        )
    }
}
