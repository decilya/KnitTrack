package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.repository.SessionRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/** Новые время и ряды сохранённой сессии [session]. */
data class SessionCorrection(val session: Session, val duration: Duration, val rows: RowCount)

/** Исправляет сохранённую сессию. Пустой она стать не может: для этого есть удаление. */
class CorrectSessionService @Inject constructor(
    private val sessionRepository: SessionRepository,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<SessionCorrection, Unit>(dispatcher) {

    override suspend fun execute(params: SessionCorrection): Result<Unit> {
        if (params.duration == Duration.ZERO && params.rows == RowCount.ZERO) {
            return Result.Error(AppError.ValidationError(ErrorCode.EMPTY_SESSION))
        }
        return sessionRepository.updateSession(params.session.corrected(params.duration, params.rows))
    }
}
