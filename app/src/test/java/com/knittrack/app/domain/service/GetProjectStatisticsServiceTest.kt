package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.DailyStat
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.repository.SessionRepository
import io.mockk.coEvery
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
    private val service = GetProjectStatisticsService(
        sessionRepository, FakeTimeProvider(zone = MOSCOW), coroutineRule.testDispatcher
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
        coEvery { sessionRepository.getSessionsByProjectId(projectId) } returns Result.Success(
            listOf(
                session(monday.atTime(23, 30), seconds = 600, rows = 5),
                session(monday.plusDays(1).atTime(1, 0), seconds = 1200, rows = 7),
                session(monday.plusDays(1).atTime(20, 0), seconds = 0, rows = 3)
            )
        )

        assertEquals(
            Result.Success(
                listOf(
                    DailyStat(monday.plusDays(1), Duration.create(1200L), RowCount.create(10)),
                    DailyStat(monday, Duration.create(600L), RowCount.create(5))
                )
            ),
            service(projectId)
        )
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
