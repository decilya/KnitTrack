package com.knittrack.app.core.common

import com.knittrack.app.domain.entity.ThemeMode
import com.knittrack.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** [SettingsRepository] с настройками по умолчанию; запоминает только просьбу об оценке. */
class FakeSettingsRepository : SettingsRepository {

    override val themeModeFlow: Flow<ThemeMode> = MutableStateFlow(ThemeMode.SYSTEM)
    override val hapticsEnabledFlow: Flow<Boolean> = MutableStateFlow(true)
    override val keepScreenOnFlow: Flow<Boolean> = MutableStateFlow(true)
    override val legendAddButtonVisibleFlow: Flow<Boolean> = MutableStateFlow(true)
    override val editTutorialShownFlow: Flow<Boolean> = MutableStateFlow(false)

    override val crashReportsChoiceFlow: Flow<Boolean?> = MutableStateFlow(null)

    override val reviewRequestedFlow = MutableStateFlow(false)
    override suspend fun markReviewRequested() = Result.Success(Unit).also { reviewRequestedFlow.value = true }

    override suspend fun setThemeMode(mode: ThemeMode) = Result.Success(Unit)
    override suspend fun setHapticsEnabled(enabled: Boolean) = Result.Success(Unit)
    override suspend fun setKeepScreenOn(enabled: Boolean) = Result.Success(Unit)
    override suspend fun setLegendAddButtonVisible(enabled: Boolean) = Result.Success(Unit)
    override suspend fun setCrashReportsEnabled(enabled: Boolean) = Result.Success(Unit)
    override suspend fun setEditTutorialShown(shown: Boolean) = Result.Success(Unit)
}
