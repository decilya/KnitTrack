package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.TimeProvider
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.entity.SessionId
import com.knittrack.app.domain.repository.SessionRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/**
 * Сохраняет сессию вязания вместе с итогами проекта одной транзакцией
 * [SessionRepository.addSessionAtomically].
 *
 * Сессия — это время, ряды или и то и другое: ряды можно считать и без таймера.
 */
class SaveSessionService @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val timeProvider: TimeProvider,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<SaveSessionParams, SessionId>(dispatcher) {

    /**
     * @return id новой сессии; [ErrorCode.EMPTY_SESSION], если нет ни времени, ни рядов;
     *   ошибка БД, если запись не удалась.
     */
    override suspend fun execute(params: SaveSessionParams): Result<SessionId> {
        if (params.duration == Duration.ZERO && params.rowCount == RowCount.ZERO) {
            return Result.Error(AppError.ValidationError(ErrorCode.EMPTY_SESSION))
        }
        return sessionRepository.addSessionAtomically(params.toSession(now = timeProvider.currentTimeMillis()))
    }

    private fun SaveSessionParams.toSession(now: Long): Session {
        val start = startTimestamp ?: now
        return Session(
            projectId = projectId,
            startTimestamp = start,
            endTimestamp = start + duration.seconds * MILLIS_IN_SECOND,
            durationSeconds = duration,
            rowCount = rowCount,
            updatedAt = now
        )
    }

    private companion object {
        const val MILLIS_IN_SECOND = 1000L
    }
}
