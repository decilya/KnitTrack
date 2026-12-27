package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.DailyStat
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectTotals
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.model.ProjectStatistics
import com.knittrack.app.domain.repository.ProjectRepository
import com.knittrack.app.domain.repository.SessionRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Статистика проекта по дням. */
class GetProjectStatisticsServiceTest : BaseTest() {

    private val projectId = ProjectId.create(1L)
    private val sessionRepository: SessionRepository = mockk()
    private val project = mockk<Project> {
        every { totals } returns ProjectTotals(rows = RowCount.create(40), targetRows = RowCount.create(100))
    }
    private val projectRepository = mockk<ProjectRepository> {
        coEvery { getProjectById(projectId) } returns Result.Success(project)
    }
    private val service = GetProjectStatisticsService(
        sessionRepository, projectRepository, FakeTimeProvider(zone = MOSCOW), coroutineRule.testDispatcher
    )

    private fun session(start: LocalDateTime, seconds: Long, rows: Int): Session {
        val startMillis = start.atZone(MOSCOW).toInstant().toEpochMilli()
        return Session(
            projectId = projectId, startTimestamp = startMillis, endTimestamp = startMillis + seconds * 1000L,
            durationSeconds = Duration.create(seconds), rowCount = RowCount.create(rows), updatedAt = startMillis
        )
    }

    /** День считается по часам пользователя: сессия в час ночи не уезжает во вчера, как было бы в UTC. */
    @Test
    fun sessionsAreGroupedByLocalDayNewestFirst() = runTest {
        val monday = LocalDate.of(2026, 12, 21)
        val late = session(monday.atTime(23, 30), seconds = 600, rows = 5)
        val night = session(monday.plusDays(1).atTime(1, 0), seconds = 1200, rows = 7)
        val evening = session(monday.plusDays(1).atTime(20, 0), seconds = 0, rows = 3)
        coEvery { sessionRepository.getSessionsByProjectId(projectId) } returns
            Result.Success(listOf(late, night, evening))
        val tuesday = DailyStat(monday.plusDays(1), listOf(evening, night))

        val expected = ProjectStatistics(
            days = listOf(tuesday, DailyStat(monday, listOf(late))), pace = null, rowsLeft = RowCount.create(60)
        )
        assertEquals(Result.Success(expected), service(projectId))
        assertEquals(Duration.create(1200L) to RowCount.create(10), tuesday.time to tuesday.rows)
    }

    /** Ошибка чтения доходит до экрана как есть. */
    @Test
    fun repositoryErrorIsReturned() = runTest {
        val failure = Result.Error(AppError.DatabaseError(IllegalStateException("db")))
        coEvery { sessionRepository.getSessionsByProjectId(projectId) } returns failure

        assertEquals(failure, service(projectId))
    }

    private companion object {
        val MOSCOW: ZoneId = ZoneId.of("Europe/Moscow")
    }
}
