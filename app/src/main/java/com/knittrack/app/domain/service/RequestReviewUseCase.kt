package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.repository.SessionRepository
import com.knittrack.app.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Решает, пора ли попросить оценку: один раз, когда человек уже поработал с приложением.
 *
 * Возвращает true и запоминает это. Не удалось запомнить — ошибка, и просить нельзя:
 * иначе просьба повторялась бы после каждой сессии.
 */
class RequestReviewUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val settingsRepository: SettingsRepository,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<Unit, Boolean>(dispatcher) {

    override suspend fun execute(params: Unit): Result<Boolean> {
        if (settingsRepository.reviewRequestedFlow.first()) return Result.Success(false)
        return sessionRepository.countSessions().flatMap { count ->
            if (count < SESSIONS_BEFORE_REVIEW) {
                Result.Success(false)
            } else {
                settingsRepository.markReviewRequested().map { true }
            }
        }
    }

    private companion object {
        const val SESSIONS_BEFORE_REVIEW = 5
    }
}
