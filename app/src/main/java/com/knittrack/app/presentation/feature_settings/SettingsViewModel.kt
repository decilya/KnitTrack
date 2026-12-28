package com.knittrack.app.presentation.feature_settings

import androidx.annotation.StringRes
import com.knittrack.app.R
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.localization.LocaleService
import com.knittrack.app.domain.entity.ThemeMode
import com.knittrack.app.domain.repository.DataExporter
import com.knittrack.app.domain.repository.DataImporter
import com.knittrack.app.domain.repository.SettingsRepository
import com.knittrack.app.presentation.common.UserFiles
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val localeService: LocaleService,
    private val dataExporter: DataExporter,
    private val dataImporter: DataImporter,
    private val userFiles: UserFiles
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
                .combine(settingsRepository.crashReportsChoiceFlow, ::Pair)
                .collect { (snapshot, crashReportsChoice) ->
                    _state.update {
                        it.copy(
                            themeMode = snapshot.theme,
                            hapticsEnabled = snapshot.hapticsEnabled,
                            keepScreenOn = snapshot.keepScreenOn,
                            currentLanguage = snapshot.language,
                            legendAddButtonVisible = snapshot.legendAddButtonVisible,
                            crashReportsEnabled = crashReportsChoice != false,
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

            is SettingsContract.Action.ToggleCrashReports ->
                persist("crash reports") { settingsRepository.setCrashReportsEnabled(action.enabled) }

            is SettingsContract.Action.ChangeLanguage ->
                persist("language") { localeService.setLanguage(action.code) }

            is SettingsContract.Action.RequestExport ->
                exportData(action.open)

            is SettingsContract.Action.ImportData ->
                importData(action.open)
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

    private fun exportData(open: () -> OutputStream?) {
        if (_state.value.isExporting) return
        _state.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            val saved = userFiles.use(open) { dataExporter.exportTo(it) }
            _state.update { it.copy(isExporting = false) }
            showMessage(
                when (saved) {
                    is Result.Success -> R.string.settings_export_success
                    is Result.Error -> R.string.settings_export_error
                }
            )
        }
    }

    private fun importData(open: () -> InputStream?) {
        if (_state.value.isImporting) return
        _state.update { it.copy(isImporting = true) }
        viewModelScope.launch {
            val imported = userFiles.use(open) { dataImporter.importFrom(it) }
            _state.update { it.copy(isImporting = false) }
            when (imported) {
                is Result.Success -> showMessage(R.string.settings_import_success)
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

    /** Значения потоков настроек на один момент. */
    private data class SettingsSnapshot(
        val theme: ThemeMode,
        val hapticsEnabled: Boolean,
        val language: String,
        val legendAddButtonVisible: Boolean,
        val keepScreenOn: Boolean
    )
}
