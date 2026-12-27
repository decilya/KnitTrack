package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.FakeSettingsRepository
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.repository.SessionRepository
import com.knittrack.app.domain.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Когда просить оценку. */
class RequestReviewUseCaseTest : BaseTest() {

    private val sessions = mockk<SessionRepository>()

    private fun useCase(settings: SettingsRepository) =
        RequestReviewUseCase(sessions, settings, coroutineRule.testDispatcher)

    /** С пятой сессии и один раз: на шестой уже не просим. */
    @Test
    fun reviewIsRequestedOnce() = runTest {
        coEvery { sessions.countSessions() } returnsMany listOf(4, 5, 6).map { Result.Success(it) }
        val requestReview = useCase(FakeSettingsRepository())

        assertEquals(listOf(false, true, false).map { Result.Success(it) }, List(3) { requestReview(Unit) })
    }

    /** Не запомнили — не просим, иначе просьба повторится. */
    @Test
    fun failedMarkMeansNoRequest() = runTest {
        val failure = Result.Error(AppError.IoError(IllegalStateException("disk")))
        val settings = mockk<SettingsRepository> {
            every { reviewRequestedFlow } returns flowOf(false)
            coEvery { markReviewRequested() } returns failure
        }
        coEvery { sessions.countSessions() } returns Result.Success(5)

        assertEquals(failure, useCase(settings)(Unit))
    }
}
