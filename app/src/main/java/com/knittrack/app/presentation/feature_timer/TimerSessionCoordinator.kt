package com.knittrack.app.presentation.feature_timer

import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.SessionId
import com.knittrack.app.domain.model.SessionDraft
import com.knittrack.app.domain.repository.SessionDraftRepository
import com.knittrack.app.domain.service.RequestReviewUseCase
import com.knittrack.app.domain.service.SaveSessionParams
import com.knittrack.app.domain.service.SaveSessionService
import com.knittrack.app.domain.service.TimerService
import com.knittrack.app.domain.service.TimerState
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Координатор жизненного цикла сессии таймера.
 *
 * SRP: одна причина изменения — сессия (время, её владелец и сохранение).
 * State экрана собирает [TimerViewModel]; координатор отдаёт только потоки
 * и результаты.
 *
 * @property timerService Движок таймера.
 * @property saveSessionService Сохранение завершённой сессии.
 * @property draftRepository Незавершённая сессия: проект и ряды.
 * @property requestReview Пора ли попросить оценку после сохранения.
 */
class TimerSessionCoordinator @Inject constructor(
    private val timerService: TimerService,
    private val saveSessionService: SaveSessionService,
    private val draftRepository: SessionDraftRepository,
    private val requestReview: RequestReviewUseCase
) {

    /** Прошедшее время, секунды. */
    val elapsedTime: StateFlow<Long> = timerService.elapsedTime

    /** Состояние таймера (IDLE / RUNNING / PAUSED). */
    val state: StateFlow<TimerState> = timerService.state

    /** Метка старта сессии (wall clock, мс). */
    val sessionStartTime: Long
        get() = timerService.sessionStartTime.value

    /**
     * Незавершённая сессия, если она есть. Ждёт восстановления таймера, чтобы
     * время и владелец сессии читались согласованно.
     */
    suspend fun restoredDraft(): SessionDraft? {
        timerService.isRestored.first { it }
        return draftRepository.find()
    }

    /** Запоминает владельца сессии и набранные ряды; уход с экрана запись не отменяет. */
    suspend fun saveDraft(draft: SessionDraft): Result<Unit> = withContext(NonCancellable) { draftRepository.save(draft) }

    /** Запускает или продолжает таймер. */
    fun start() = timerService.start()

    /** Ставит таймер на паузу. */
    fun pause() = timerService.pause()

    /** Завершает сессию: обнуляет время и забывает её владельца. */
    suspend fun reset() {
        timerService.reset()
        draftRepository.clear()
    }

    /**
     * Сохраняет сессию.
     *
     * @param params Параметры (проект, начало, длительность, ряды).
     * @return [Result.Success] с ID сессии; [Result.Error] с ValidationError (пустая)
     *   или DatabaseError (сбой БД).
     */
    suspend fun saveSession(params: SaveSessionParams): Result<SessionId> =
        saveSessionService(params)

    /** Пора ли показать окно оценки; если узнать не удалось — нет. */
    suspend fun isTimeForReview(): Boolean = requestReview(Unit) == Result.Success(true)
}
