package com.knittrack.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.preferences.SettingsKeys
import com.knittrack.app.core.preferences.editSafely
import com.knittrack.app.core.preferences.safeData
import com.knittrack.app.domain.model.ClockReading
import com.knittrack.app.domain.model.TimerSnapshot
import com.knittrack.app.domain.repository.TimerSnapshotRepository
import com.knittrack.app.domain.service.TimerState
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Реализация [TimerSnapshotRepository] на DataStore Preferences.
 *
 * @param dataStore Единый DataStore приложения.
 */
class TimerSnapshotRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : TimerSnapshotRepository {

    override suspend fun find(): TimerSnapshot? = dataStore.safeData.first().let { preferences ->
        TimerSnapshot(
            state = preferences[SettingsKeys.TIMER_STATE]?.let(TimerState::fromStringOrNull) ?: return@let null,
            sessionStartTime = preferences[SettingsKeys.TIMER_SESSION_START_TIME]?.takeIf { it > 0L }
                ?: return@let null,
            elapsedMillis = preferences[SettingsKeys.TIMER_ELAPSED] ?: return@let null,
            measuredAt = ClockReading(
                monotonic = preferences[SettingsKeys.TIMER_MEASURED_MONOTONIC] ?: return@let null,
                wallClock = preferences[SettingsKeys.TIMER_MEASURED_WALL] ?: return@let null,
                bootCount = preferences[SettingsKeys.TIMER_BOOT_COUNT] ?: return@let null
            )
        )
    }

    override suspend fun save(snapshot: TimerSnapshot): Result<Unit> = dataStore.editSafely("saveTimerSnapshot") {
        it[SettingsKeys.TIMER_STATE] = snapshot.state.name
        it[SettingsKeys.TIMER_SESSION_START_TIME] = snapshot.sessionStartTime
        it[SettingsKeys.TIMER_ELAPSED] = snapshot.elapsedMillis
        it[SettingsKeys.TIMER_MEASURED_MONOTONIC] = snapshot.measuredAt.monotonic
        it[SettingsKeys.TIMER_MEASURED_WALL] = snapshot.measuredAt.wallClock
        it[SettingsKeys.TIMER_BOOT_COUNT] = snapshot.measuredAt.bootCount
    }

    override suspend fun clear(): Result<Unit> = dataStore.editSafely("clearTimerSnapshot") {
        it.remove(SettingsKeys.TIMER_STATE)
        it.remove(SettingsKeys.TIMER_SESSION_START_TIME)
        it.remove(SettingsKeys.TIMER_ELAPSED)
        it.remove(SettingsKeys.TIMER_MEASURED_MONOTONIC)
        it.remove(SettingsKeys.TIMER_MEASURED_WALL)
        it.remove(SettingsKeys.TIMER_BOOT_COUNT)
    }
}
