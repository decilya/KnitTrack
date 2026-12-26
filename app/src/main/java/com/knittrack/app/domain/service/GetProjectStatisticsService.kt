package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.TimeProvider
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.DailyStat
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.repository.SessionRepository
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher

/**
 * Статистика проекта по дням, сначала новые; дни без вязания пропущены.
 *
 * Сессия целиком относится к дню, в который началась, в часовом поясе пользователя.
 */
class GetProjectStatisticsService @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val timeProvider: TimeProvider,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<ProjectId, List<DailyStat>>(dispatcher) {

    override suspend fun execute(params: ProjectId): Result<List<DailyStat>> =
        sessionRepository.getSessionsByProjectId(params).map(::groupByDay)

    private fun groupByDay(sessions: List<Session>): List<DailyStat> {
        val zone = timeProvider.zone()
        return sessions
            .groupBy { Instant.ofEpochMilli(it.startTimestamp).atZone(zone).toLocalDate() }
            .map { (day, daySessions) -> daySessions.toDailyStat(day) }
            .sortedByDescending { it.day }
    }

    private fun List<Session>.toDailyStat(day: LocalDate) = DailyStat(
        day = day,
        time = Duration.create(sumOf { it.durationSeconds.seconds }),
        rows = RowCount.create(sumOf { it.rowCount.value })
    )
}
