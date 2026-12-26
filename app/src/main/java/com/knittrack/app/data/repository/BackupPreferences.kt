package com.knittrack.app.data.repository

import com.knittrack.app.core.common.Result
import com.knittrack.app.core.localization.LocaleService
import com.knittrack.app.data.dto.SettingsDto
import com.knittrack.app.domain.entity.ThemeMode
import com.knittrack.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first
import timber.log.Timber
import javax.inject.Inject

/** Переносит пользовательские предпочтения между DataStore и бэкапом. */
class BackupPreferences @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val localeService: LocaleService
) {
    /** Текущие предпочтения устройства. */
    suspend fun read(): SettingsDto = SettingsDto(
        themeMode = settingsRepository.themeModeFlow.first().name,
        hapticsEnabled = settingsRepository.hapticsEnabledFlow.first(),
        keepScreenOn = settingsRepository.keepScreenOnFlow.first(),
        legendAddButtonVisible = settingsRepository.legendAddButtonVisibleFlow.first(),
        language = localeService.getCurrentLanguageFlow().first()
    )

    /**
     * Применяет предпочтения из бэкапа; отсутствующие поля не меняются.
     * Сбой настройки не отменяет уже импортированные данные — только пишется в лог.
     */
    suspend fun apply(settings: SettingsDto) {
        settings.themeMode?.let { report(settingsRepository.setThemeMode(ThemeMode.fromString(it))) }
        settings.hapticsEnabled?.let { report(settingsRepository.setHapticsEnabled(it)) }
        settings.keepScreenOn?.let { report(settingsRepository.setKeepScreenOn(it)) }
        settings.legendAddButtonVisible?.let { report(settingsRepository.setLegendAddButtonVisible(it)) }
        settings.language?.let { report(localeService.setLanguage(it)) }
    }

    private fun report(result: Result<Unit>) {
        if (result is Result.Error) Timber.w(result.error.cause, "Preference from backup was not applied")
    }
}
