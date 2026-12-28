package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.entity.SessionId
import com.knittrack.app.domain.repository.SessionRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/** Сохранение сессии: что попадает в базу и что туда не попадает. */
class SaveSessionServiceTest : BaseTest() {

    private val repository: SessionRepository = mockk()
    private val service =
        SaveSessionService(repository, FakeTimeProvider(wallClock = NOW), UuidGenerator(), coroutineRule.testDispatcher)

    private fun params(start: Long?, seconds: Long, rows: Int) = SaveSessionParams(
        projectId = ProjectId.create(1L), startTimestamp = start,
        duration = Duration.create(seconds), rowCount = RowCount.create(rows)
    )

    /** Без времени и без рядов сохранять нечего. */
    @Test
    fun emptySessionIsRejected() = runTest {
        val outcome = service(params(start = 1_000L, seconds = 0, rows = 0))

        assertEquals(ErrorCode.EMPTY_SESSION, (outcome as Result.Error).error.code)
        coVerify(exactly = 0) { repository.addSessionAtomically(any()) }
    }

    /** Сессия кончается через свою длительность; ряды без таймера относятся к моменту сохранения. */
    @Test
    fun sessionIsSavedWithItsTimeAndRows() = runTest {
        val saved = slot<Session>()
        coEvery { repository.addSessionAtomically(capture(saved)) } returns Result.Success(SessionId.create(10L))

        assertEquals(Result.Success(SessionId.create(10L)), service(params(start = 1_000L, seconds = 4, rows = 5)))
        assertEquals("с таймером", listOf(1_000L, 5_000L), saved.captured.run { listOf(startTimestamp, endTimestamp) })
        assertEquals(RowCount.create(5), saved.captured.rowCount)

        val firstKey = saved.captured.uuid

        service(params(start = null, seconds = 0, rows = 3))
        assertNotNull(firstKey)
        assertNotEquals("у каждой сессии свой ключ", firstKey, saved.captured.uuid)
        assertEquals("без таймера", listOf(NOW, NOW), saved.captured.run { listOf(startTimestamp, endTimestamp) })
        assertEquals(RowCount.create(3), saved.captured.rowCount)
    }

    /** Сбой записи доходит до экрана: иначе он сбросил бы несохранённую сессию. */
    @Test
    fun saveFailureIsReturned() = runTest {
        val failure = Result.Error(AppError.DatabaseError(IllegalStateException("db")))
        coEvery { repository.addSessionAtomically(any()) } returns failure

        assertEquals(failure, service(params(start = 1_000L, seconds = 4, rows = 5)))
    }

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}
