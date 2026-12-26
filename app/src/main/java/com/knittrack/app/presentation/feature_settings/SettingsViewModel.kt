package com.knittrack.app.presentation.feature_settings

import com.knittrack.app.presentation.common.consume
import androidx.annotation.StringRes
import com.knittrack.app.R
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.localization.LocaleService
import com.knittrack.app.domain.entity.ThemeMode
import com.knittrack.app.domain.repository.SettingsRepository
import com.knittrack.app.domain.service.ExportDataService
import com.knittrack.app.domain.service.ImportDataService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject

/**
 * ViewModel для экрана настроек.
 *
 * Собирает настройки приложения и запускает экспорт и импорт данных.
 * Язык влияет на Configuration, поэтому после смены требуется recreate() Activity.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val localeService: LocaleService,
    private val exportDataService: ExportDataService,
    private val importDataService: ImportDataService
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsContract.State())
    val state: StateFlow<SettingsContract.State> = _state.asStateFlow()

    private val _effect = Channel<SettingsContract.Effect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    init {
        _state.update { it.copy(supportedLanguages = localeService.supportedLanguages) }
        observeSettings()
    }

    /**
     * Объединяет потоки настроек в один.
     * combine + update сохраняет isExporting/isImporting при изменении любого потока.
     */
    private fun observeSettings() {
        viewModelScope.launch {
            combine(
                settingsRepository.themeModeFlow,
                settingsRepository.hapticsEnabledFlow,
                localeService.getCurrentLanguageFlow(),
                settingsRepository.legendAddButtonVisibleFlow,
                settingsRepository.keepScreenOnFlow,
                ::SettingsSnapshot
            )
                .collect { snapshot ->
                    _state.update {
                        it.copy(
                            themeMode = snapshot.theme,
                            hapticsEnabled = snapshot.hapticsEnabled,
                            keepScreenOn = snapshot.keepScreenOn,
                            currentLanguage = snapshot.language,
                            legendAddButtonVisible = snapshot.legendAddButtonVisible,
                            isLoading = false
                        )
                    }
                }
        }
    }

    /** Обрабатывает действие экрана настроек. */
    fun onAction(action: SettingsContract.Action) {
        when (action) {
            is SettingsContract.Action.ChangeThemeMode ->
                persist("theme mode") { settingsRepository.setThemeMode(action.mode) }

            is SettingsContract.Action.ToggleHaptics ->
                persist("haptics") { settingsRepository.setHapticsEnabled(action.enabled) }

            is SettingsContract.Action.ToggleKeepScreenOn ->
                persist("keep screen on") { settingsRepository.setKeepScreenOn(action.enabled) }

            is SettingsContract.Action.ToggleLegendAddButton ->
                persist("legend add button") { settingsRepository.setLegendAddButtonVisible(action.enabled) }

            is SettingsContract.Action.ChangeLanguage ->
                changeLanguage(action.code)

            is SettingsContract.Action.RequestExport ->
                exportData(action.outputStream)

            is SettingsContract.Action.ImportData ->
                importData(action.inputStream)
        }
    }

    /** Сохраняет настройку [name]; о сбое сообщает пользователю. */
    private fun persist(name: String, write: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            val result = write()
            if (result is Result.Error) {
                Timber.e(result.error.cause, "Failed to save setting: %s", name)
                showMessage(R.string.settings_error_generic)
            }
        }
    }

    /**
     * Меняет язык и эмитит [SettingsContract.Effect.RecreateActivity], чтобы Screen
     * переприменил ресурсы.
     */
    private fun changeLanguage(code: String) {
        viewModelScope.launch {
            when (val r = localeService.setLanguage(code)) {
                is Result.Success -> _effect.send(SettingsContract.Effect.RecreateActivity)
                is Result.Error -> {
                    Timber.e(r.error.cause, "Failed to change language to: %s", code)
                    showMessage(R.string.settings_error_generic)
                }
            }
        }
    }

    private fun exportData(outputStream: OutputStream) {
        if (_state.value.isExporting) return
        _state.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            val saved = outputStream.consume { exportDataService(it) }
            _state.update { it.copy(isExporting = false) }
            showMessage(
                when (saved) {
                    is Result.Success -> R.string.settings_export_success
                    is Result.Error -> R.string.settings_export_error
                }
            )
        }
    }

    private fun importData(inputStream: InputStream) {
        if (_state.value.isImporting) return
        _state.update { it.copy(isImporting = true) }
        viewModelScope.launch {
            val imported = inputStream.consume { importDataService(it) }
            _state.update { it.copy(isImporting = false) }
            when (imported) {
                is Result.Success -> announceImportSuccess()
                is Result.Error -> showMessage(importErrorMessage(imported.error.code))
            }
        }
    }

    /** Причины, которые пользователь может исправить, называются прямо. */
    @StringRes
    private fun importErrorMessage(code: ErrorCode): Int = when (code) {
        ErrorCode.IMPORT_ROW_CONFLICT -> R.string.error_import_row_conflict
        ErrorCode.INVALID_BACKUP_OPERATIONS -> R.string.error_invalid_backup
        else -> R.string.settings_import_error
    }

    private suspend fun showMessage(@StringRes messageRes: Int) =
        _effect.send(SettingsContract.Effect.ShowMessage(messageRes))

    /** Сообщает об успехе; если бэкап сменил язык, экран пересоздаётся. */
    private suspend fun announceImportSuccess() {
        val languageBefore = _state.value.currentLanguage
        showMessage(R.string.settings_import_success)
        if (localeService.getCurrentLanguageFlow().first() != languageBefore) {
            _effect.send(SettingsContract.Effect.RecreateActivity)
        }
    }

    /** Значения потоков настроек на один момент. */
    private data class SettingsSnapshot(
        val theme: ThemeMode,
        val hapticsEnabled: Boolean,
        val language: String,
        val legendAddButtonVisible: Boolean,
        val keepScreenOn: Boolean
    )
}
