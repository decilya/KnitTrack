package com.knittrack.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.preferences.SettingsKeys
import com.knittrack.app.core.preferences.editSafely
import com.knittrack.app.core.preferences.safeData
import com.knittrack.app.domain.entity.ThemeMode
import com.knittrack.app.domain.repository.SettingsRepository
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

    override val crashReportsEnabledFlow: Flow<Boolean> = dataStore.safeData
        .map { it[SettingsKeys.CRASH_REPORTS_ENABLED] ?: true }

    override suspend fun setCrashReportsEnabled(enabled: Boolean): Result<Unit> =
        dataStore.editSafely("setCrashReportsEnabled") { it[SettingsKeys.CRASH_REPORTS_ENABLED] = enabled }

    override val reviewRequestedFlow: Flow<Boolean> = dataStore.safeData
        .map { it[SettingsKeys.REVIEW_REQUESTED] ?: false }

    override suspend fun markReviewRequested(): Result<Unit> =
        dataStore.editSafely("markReviewRequested") { it[SettingsKeys.REVIEW_REQUESTED] = true }
}
