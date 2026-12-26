package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.repository.SessionDraftRepository
import com.knittrack.app.domain.repository.SessionRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/** Сколько сессий пропадёт вместе с проектом: сохранённые и незавершённая. */
class CountProjectSessionsService @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val draftRepository: SessionDraftRepository,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<ProjectId, Int>(dispatcher) {

    override suspend fun execute(params: ProjectId): Result<Int> {
        val unfinished = if (draftRepository.find()?.projectId == params) 1 else 0
        return sessionRepository.getSessionsByProjectId(params).map { it.size + unfinished }
    }
}
