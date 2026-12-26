package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.repository.ProjectRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/**
 * Какую схему привязать к проекту.
 *
 * @property patternId Новая схема; null — отвязать.
 */
data class AttachPatternParams(val projectId: ProjectId, val patternId: PatternId?)

/** Привязывает схему к проекту. Повторный выбор той же схемы не сбрасывает ряд. */
class AttachPatternService @Inject constructor(
    private val projectRepository: ProjectRepository,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<AttachPatternParams, Unit>(dispatcher) {

    override suspend fun execute(params: AttachPatternParams): Result<Unit> =
        projectRepository.getProjectById(params.projectId).flatMap { project ->
            if (project.progress.patternId == params.patternId) {
                Result.Success(Unit)
            } else {
                projectRepository.attachPattern(params.projectId, params.patternId)
            }
        }
}
