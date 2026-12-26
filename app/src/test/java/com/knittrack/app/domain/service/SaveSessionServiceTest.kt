package com.knittrack.app.domain.service

import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.domain.repository.SessionRepository
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.entity.SessionId
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Юнит-тесты для [SaveSessionService].
 * Проверяют валидацию входных данных и корректное делегирование атомарного сохранения в репозиторий.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SaveSessionServiceTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val sessionRepository: SessionRepository = mockk()
    private val timeProvider = FakeTimeProvider()
    private val service = SaveSessionService(sessionRepository, timeProvider, testDispatcher)

    /** Без времени и без рядов сохранять нечего. */
    @Test
    fun invokeReturnsValidationErrorWhenSessionIsEmpty() = runTest {
        // Arrange
        val params = SaveSessionParams(projectId = ProjectId.create(1L), startTimestamp = 1_000L, duration = Duration.ZERO, rowCount = RowCount.ZERO)
        
        // Act
        val result = service(params)
        
        // Assert
        assertTrue(result is Result.Error)
        assertEquals(ErrorCode.EMPTY_SESSION, (result as Result.Error).error.code)
        coVerify(exactly = 0) { sessionRepository.addSessionAtomically(any()) }
    }

    /** Ряды, набранные без таймера, — сессия нулевой длины, отнесённая к моменту сохранения. */
    @Test
    fun rowsWithoutTimeAreSavedAtCurrentMoment() = runTest {
        timeProvider.wallClock = NOW
        val saved = slot<Session>()
        coEvery { sessionRepository.addSessionAtomically(capture(saved)) } returns Result.Success(SessionId.create(10L))
        val params = SaveSessionParams(
            projectId = ProjectId.create(1L), startTimestamp = null, duration = Duration.ZERO, rowCount = RowCount.create(3)
        )

        assertTrue(service(params) is Result.Success)

        assertEquals(NOW, saved.captured.startTimestamp)
        assertEquals(NOW, saved.captured.endTimestamp)
        assertEquals(RowCount.create(3), saved.captured.rowCount)
    }

    /**
     * Проверяет успешный сценарий: валидные параметры передаются в атомарный метод репозитория.
     */
    @Test
    fun invokeDelegatesToAtomicRepositoryMethodOnSuccess() = runTest {
        // Arrange
        val params = SaveSessionParams(projectId = ProjectId.create(1L), startTimestamp = 1_000L, duration = Duration.create(4L), rowCount = RowCount.create(5))
        coEvery { sessionRepository.addSessionAtomically(any()) } returns Result.Success(SessionId.create(10L))
        
        // Act
        val result = service(params)
        
        // Assert
        assertTrue(result is Result.Success)
        assertEquals(SessionId.create(10L), (result as Result.Success).data)
        coVerify { sessionRepository.addSessionAtomically(any()) }
    }

    /**
     * Проверяет, что ошибка репозитория корректно прокидывается наверх.
     */
    @Test
    fun invokeReturnsErrorWhenAtomicRepositoryMethodFails() = runTest {
        // Arrange
        val params = SaveSessionParams(projectId = ProjectId.create(1L), startTimestamp = 1_000L, duration = Duration.create(4L), rowCount = RowCount.create(5))
        coEvery { sessionRepository.addSessionAtomically(any()) } returns 
            Result.Error(AppError.DatabaseError(Exception("DB constraint fail")))
        
        // Act
        val result = service(params)
        
        // Assert
        assertTrue(result is Result.Error)
        coVerify { sessionRepository.addSessionAtomically(any()) }
    }

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}
