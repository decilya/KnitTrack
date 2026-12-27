package com.knittrack.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.preferences.SettingsKeys
import com.knittrack.app.core.preferences.editSafely
import com.knittrack.app.core.preferences.safeData
import com.knittrack.app.domain.entity.ThemeMode
import com.knittrack.app.domain.model.ClockReading
import com.knittrack.app.domain.model.TimerSnapshot
import com.knittrack.app.domain.repository.SettingsRepository
import com.knittrack.app.domain.service.TimerState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Реализация [SettingsRepository] на DataStore Preferences.
 *
 * Все значения хранятся в общем DataStore<Preferences>, предоставляемом
 * core/di/DataStoreModule. Тема сериализуется как [ThemeMode.name] и
 * восстанавливается через [ThemeMode.fromString] с fallback на SYSTEM.
 *
 * @param dataStore Единый DataStore приложения (не создаётся локально —
 *   иначе был бы краш "multiple DataStores active for the same file").
 */
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : SettingsRepository {

    override val themeModeFlow: Flow<ThemeMode> = dataStore.safeData
        .map { prefs ->
            ThemeMode.fromString(prefs[SettingsKeys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
        }

    override val hapticsEnabledFlow: Flow<Boolean> = dataStore.safeData
        .map { it[SettingsKeys.HAPTICS_ENABLED] ?: true }

    override val legendAddButtonVisibleFlow: Flow<Boolean> = dataStore.safeData
        .map { it[SettingsKeys.LEGEND_ADD_BUTTON_VISIBLE] ?: true }

    override val editTutorialShownFlow: Flow<Boolean> = dataStore.safeData
        .map { it[SettingsKeys.EDIT_TUTORIAL_SHOWN] ?: false }

    override suspend fun setThemeMode(mode: ThemeMode): Result<Unit> =
        dataStore.editSafely("setThemeMode") { it[SettingsKeys.THEME_MODE] = mode.name }

    override val keepScreenOnFlow: Flow<Boolean> = dataStore.safeData
        .map { it[SettingsKeys.KEEP_SCREEN_ON] ?: true }

    override suspend fun setKeepScreenOn(enabled: Boolean): Result<Unit> =
        dataStore.editSafely("setKeepScreenOn") { it[SettingsKeys.KEEP_SCREEN_ON] = enabled }

    override suspend fun setHapticsEnabled(enabled: Boolean): Result<Unit> =
        dataStore.editSafely("setHapticsEnabled") { it[SettingsKeys.HAPTICS_ENABLED] = enabled }

    override suspend fun setLegendAddButtonVisible(enabled: Boolean): Result<Unit> =
        dataStore.editSafely("setLegendAddButtonVisible") { it[SettingsKeys.LEGEND_ADD_BUTTON_VISIBLE] = enabled }

    override suspend fun setEditTutorialShown(shown: Boolean): Result<Unit> =
        dataStore.editSafely("setEditTutorialShown") { it[SettingsKeys.EDIT_TUTORIAL_SHOWN] = shown }

    override val reviewRequestedFlow: Flow<Boolean> = dataStore.safeData
        .map { it[SettingsKeys.REVIEW_REQUESTED] ?: false }

    override suspend fun markReviewRequested(): Result<Unit> =
        dataStore.editSafely("markReviewRequested") { it[SettingsKeys.REVIEW_REQUESTED] = true }

    override val timerSnapshotFlow: Flow<TimerSnapshot?> = dataStore.safeData
        .map { prefs ->
            val stateName = prefs[SettingsKeys.TIMER_STATE] ?: return@map null
            val state = TimerState.fromStringOrNull(stateName) ?: return@map null
            val startTime = prefs[SettingsKeys.TIMER_SESSION_START_TIME] ?: return@map null
            if (startTime <= 0L) return@map null
            TimerSnapshot(
                state = state,
                sessionStartTime = startTime,
                elapsedMillis = prefs[SettingsKeys.TIMER_ELAPSED] ?: return@map null,
                measuredAt = ClockReading(
                    monotonic = prefs[SettingsKeys.TIMER_MEASURED_MONOTONIC] ?: return@map null,
                    wallClock = prefs[SettingsKeys.TIMER_MEASURED_WALL] ?: return@map null,
                    bootCount = prefs[SettingsKeys.TIMER_BOOT_COUNT] ?: return@map null
                )
            )
        }

    override suspend fun saveTimerSnapshot(snapshot: TimerSnapshot): Result<Unit> =
        dataStore.editSafely("saveTimerSnapshot") {
            it[SettingsKeys.TIMER_STATE] = snapshot.state.name
            it[SettingsKeys.TIMER_SESSION_START_TIME] = snapshot.sessionStartTime
            it[SettingsKeys.TIMER_ELAPSED] = snapshot.elapsedMillis
            it[SettingsKeys.TIMER_MEASURED_MONOTONIC] = snapshot.measuredAt.monotonic
            it[SettingsKeys.TIMER_MEASURED_WALL] = snapshot.measuredAt.wallClock
            it[SettingsKeys.TIMER_BOOT_COUNT] = snapshot.measuredAt.bootCount
        }

    override suspend fun clearTimerSnapshot(): Result<Unit> =
        dataStore.editSafely("clearTimerSnapshot") {
            it.remove(SettingsKeys.TIMER_STATE)
            it.remove(SettingsKeys.TIMER_SESSION_START_TIME)
            it.remove(SettingsKeys.TIMER_ELAPSED)
            it.remove(SettingsKeys.TIMER_MEASURED_MONOTONIC)
            it.remove(SettingsKeys.TIMER_MEASURED_WALL)
            it.remove(SettingsKeys.TIMER_BOOT_COUNT)
        }
}
