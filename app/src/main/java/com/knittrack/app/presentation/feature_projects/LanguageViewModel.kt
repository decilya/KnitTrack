package com.knittrack.app.presentation.feature_projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knittrack.app.R
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.localization.LanguageOption
import com.knittrack.app.core.localization.LocaleService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Выбор языка на первом экране. Сам экран после смены пересоздаёт MainActivity. */
@HiltViewModel
class LanguageViewModel @Inject constructor(private val localeService: LocaleService) : ViewModel() {

    /** Языки, на которые переведено приложение. */
    val languages: List<LanguageOption> = localeService.supportedLanguages

    /** Код действующего языка. */
    val current: StateFlow<String?> = localeService.language

    private val _failures = Channel<Int>(Channel.BUFFERED)

    /** Сообщения о том, что язык не сохранился. */
    val failures: Flow<Int> = _failures.receiveAsFlow()

    /** Включает язык [code]. */
    fun choose(code: String) {
        viewModelScope.launch {
            if (localeService.setLanguage(code) is Result.Error) _failures.send(R.string.settings_error_generic)
        }
    }
}
