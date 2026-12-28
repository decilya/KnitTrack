package com.knittrack.app.presentation.feature_pattern_editor

import androidx.lifecycle.SavedStateHandle
import com.knittrack.app.core.common.ErrorStringProvider
import com.knittrack.app.domain.repository.SettingsRepository
import com.knittrack.app.presentation.common.UserFiles
import javax.inject.Inject

/**
 * Платформенные зависимости PatternEditorViewModel.
 *
 * Сгруппированы, чтобы в конструкторе ViewModel было не больше пяти параметров.
 *
 * @property settingsRepository DataStore-репозиторий (настройка «видимость кнопки Add»).
 * @property savedStateHandle Process death state (patternId, selectedRowId, isStickyMode).
 * @property errorStringProvider Провайдер строковых ресурсов для ошибок.
 * @property userFiles Файлы, в которые сохраняется схема.
 */
data class PatternEditorPlatformDeps @Inject constructor(
    val settingsRepository: SettingsRepository,
    val savedStateHandle: SavedStateHandle,
    val errorStringProvider: ErrorStringProvider,
    val userFiles: UserFiles
)
