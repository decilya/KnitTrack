package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.repository.ProjectRepository
import com.knittrack.app.domain.repository.SessionDraftRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Удаляет проект вместе с сессиями. Идущая сессия этого проекта тоже кончается:
 * иначе таймер остался бы без владельца и сохранить его было бы некуда.
 */
class DeleteProjectService @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val draftRepository: SessionDraftRepository,
    private val timerService: TimerService,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<ProjectId, Unit>(dispatcher) {

    override suspend fun execute(params: ProjectId): Result<Unit> =
        projectRepository.deleteProject(params).flatMap { endSessionOf(params) }

    private suspend fun endSessionOf(projectId: ProjectId): Result<Unit> {
        // До восстановления сброс затёрло бы сохранённым временем.
        timerService.isRestored.first { it }
        if (draftRepository.find()?.projectId != projectId) return Result.Success(Unit)
        timerService.reset()
        return draftRepository.clear()
    }
}
