package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.TimeProvider
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.DailyStat
import com.knittrack.app.domain.entity.KnittingPace
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.model.ProjectStatistics
import com.knittrack.app.domain.repository.ProjectRepository
import com.knittrack.app.domain.repository.SessionRepository
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher

/**
 * Статистика проекта: дни вязания, сначала новые, темп и остаток. Дни без вязания пропущены.
 *
 * Сессия целиком относится к дню, в который началась, в часовом поясе пользователя.
 */
class GetProjectStatisticsService @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val projectRepository: ProjectRepository,
    private val timeProvider: TimeProvider,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<ProjectId, ProjectStatistics>(dispatcher) {

    override suspend fun execute(params: ProjectId): Result<ProjectStatistics> =
        projectRepository.getProjectById(params).flatMap { project ->
            sessionRepository.getSessionsByProjectId(params).map { sessions ->
                ProjectStatistics(groupByDay(sessions), KnittingPace.of(sessions), project.totals.rowsLeft)
            }
        }

    private fun groupByDay(sessions: List<Session>): List<DailyStat> {
        val zone = timeProvider.zone()
        return sessions
            .groupBy { Instant.ofEpochMilli(it.startTimestamp).atZone(zone).toLocalDate() }
            .map { (day, daySessions) -> DailyStat(day, daySessions.sortedByDescending { it.startTimestamp }) }
            .sortedByDescending { it.day }
    }
}
