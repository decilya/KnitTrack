package com.knittrack.app.domain.repository

import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.ThemeMode
import com.knittrack.app.domain.model.TimerSnapshot
import kotlinx.coroutines.flow.Flow

/**
 * Контракт репозитория пользовательских настроек.
 *
 * Чистый интерфейс без зависимостей от Android/DataStore: Domain
 * описывает, что нужно, Data — как это хранится (DataStore Preferences).
 * Тема представлена типобезопасным enum [ThemeMode].
 */
interface SettingsRepository {

    /** Реактивный поток текущего режима темы. */
    val themeModeFlow: Flow<ThemeMode>

    /** Включена ли вибрация на прибавлении счётчика. */
    val hapticsEnabledFlow: Flow<Boolean>

    /**
     * Сохраняет выбранный режим темы.
     *
     * @param mode Новый режим.
     * @return [Result.Success] или [Result.Error] с [AppError.IoError]
     *   при сбое DataStore, либо [AppError.UnknownError].
     */
    suspend fun setThemeMode(mode: ThemeMode): Result<Unit>

    /** Включает или выключает вибрацию счётчика. */
    suspend fun setHapticsEnabled(enabled: Boolean): Result<Unit>

    /** Не гаснет ли экран, пока открыт счётчик. */
    val keepScreenOnFlow: Flow<Boolean>

    /** Включает или выключает негаснущий экран на счётчике. */
    suspend fun setKeepScreenOn(enabled: Boolean): Result<Unit>

    /** Реактивный поток флага видимости кнопки «Добавить» в легенде. */
    val legendAddButtonVisibleFlow: Flow<Boolean>

    /** Сохраняет флаг видимости кнопки «Добавить» в легенде. */
    suspend fun setLegendAddButtonVisible(enabled: Boolean): Result<Unit>

    /** Реактивный поток: показан ли одноразовый туториал Pattern Editor (P2-баг). */
    val editTutorialShownFlow: Flow<Boolean>

    /** Сохраняет флаг «туториал показан». */
    suspend fun setEditTutorialShown(shown: Boolean): Result<Unit>

    /** Просили ли уже оценить приложение. */
    val reviewRequestedFlow: Flow<Boolean>

    /** Запоминает, что оценку попросили: второй раз не спрашиваем. */
    suspend fun markReviewRequested(): Result<Unit>

    /**
     * Реактивный поток снимка таймера для восстановления после смерти
     * процесса.
     *
     * `null` — снапшота нет (таймер никогда не запускался, был сброшен,
     * или данные повреждены/неполны). Восстановление в `TimerServiceImpl`
     * при null переходит в [com.knittrack.app.domain.service.TimerState.IDLE].
     */
    val timerSnapshotFlow: Flow<TimerSnapshot?>

    /**
     * Сохраняет снимок таймера (атомарно, все поля).
     *
     * Вызывается `TimerServiceImpl` при старте, паузе и раз в минуту на ходу.
     * Не блокирует: `TimerServiceImpl` — Singleton, save в его scope.
     */
    suspend fun saveTimerSnapshot(snapshot: TimerSnapshot): Result<Unit>

    /**
     * Очищает снимок таймера (все его ключи).
     *
     * Вызывается `TimerServiceImpl.reset()` — чтобы после явного
     * сброса не осталось мусора.
     */
    suspend fun clearTimerSnapshot(): Result<Unit>
}
