package com.knittrack.app.presentation.feature_add_project

import timber.log.Timber
import com.knittrack.app.domain.service.GetAllPatternSummariesService
import com.knittrack.app.domain.model.PatternSummary
import com.knittrack.app.domain.entity.PatternId
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knittrack.app.R
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.service.AddProjectParams
import com.knittrack.app.domain.service.AddProjectService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** MVI-контракт экрана создания проекта. */
object AddProjectContract {
    /** Состояние формы. */
    data class State(
        val projectName: String = "",
        val selectedCategory: Category? = null,
        val categories: List<Category> = Category.values().toList(),
        @StringRes val nameError: Int? = null,
        @StringRes val categoryError: Int? = null,
        val targetRowCount: Int? = null,
        @StringRes val targetRowCountError: Int? = null,
        val patterns: List<PatternSummary> = emptyList(),
        val patternId: PatternId? = null,
        val isSaving: Boolean = false
    )
    
    /** Действия пользователя. */
    sealed class Intent {
        /** Изменено название. */
        data class UpdateName(val name: String) : Intent()
        /** Выбрана категория. */
        data class SelectCategory(val category: Category) : Intent()
        /** Изменено целевое число рядов. */
        data class UpdateTargetRowCount(val targetRowCount: Int?) : Intent()
        /** Выбрана схема; null — без схемы. */
        data class SelectPattern(val patternId: PatternId?) : Intent()
        /** Нажато «Сохранить». */
        object SaveProject : Intent()
    }
    
    /** Одноразовые события экрана. */
    sealed class Effect {
        /** Проект сохранён. */
        object ProjectAdded : Effect()
        /** Показать сообщение об ошибке. */
        data class ShowError(@StringRes val messageResId: Int) : Effect()
    }
}

/** ViewModel формы создания проекта. */
@HiltViewModel
class AddProjectViewModel @Inject constructor(
    private val addProjectService: AddProjectService,
    private val getAllPatternSummaries: GetAllPatternSummariesService
) : ViewModel() {
    
    private val _state = MutableStateFlow(AddProjectContract.State())
    val state: StateFlow<AddProjectContract.State> = _state.asStateFlow()
    
    private val _effect = Channel<AddProjectContract.Effect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()
    
    init {
        observePatterns()
    }

    /** Без списка схем проект всё равно можно создать, поэтому ошибка только в журнале. */
    private fun observePatterns() {
        viewModelScope.launch {
            getAllPatternSummaries(Unit).collect { result ->
                when (result) {
                    is Result.Success -> _state.update { it.copy(patterns = result.data) }
                    is Result.Error -> Timber.e(result.error.cause, "Failed to load patterns")
                }
            }
        }
    }

    /** Обрабатывает действие пользователя. */
    fun onIntent(intent: AddProjectContract.Intent) {
        when (intent) {
            is AddProjectContract.Intent.UpdateName -> {
                _state.update { it.copy(projectName = intent.name, nameError = null) }
            }
            is AddProjectContract.Intent.SelectCategory -> {
                _state.update { it.copy(selectedCategory = intent.category, categoryError = null) }
            }
            is AddProjectContract.Intent.UpdateTargetRowCount -> {
                val error = if (intent.targetRowCount != null && intent.targetRowCount < 0) {
                    R.string.error_target_negative
                } else null
                _state.update { it.copy(targetRowCount = intent.targetRowCount, targetRowCountError = error) }
            }
            is AddProjectContract.Intent.SelectPattern -> {
                _state.update { it.copy(patternId = intent.patternId) }
            }
            is AddProjectContract.Intent.SaveProject -> {
                saveProject()
            }
        }
    }
    
    private fun saveProject() {
        if (_state.value.isSaving) return
        val params = resolveInput() ?: return
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                val result = addProjectService(params)
                if (result is Result.Success) {
                    _effect.send(AddProjectContract.Effect.ProjectAdded)
                } else {
                    _effect.send(AddProjectContract.Effect.ShowError(R.string.error_project_save))
                }
            } finally {
                _state.update { it.copy(isSaving = false) }
            }
        }
    }

    /**
     * Проверяет имя и категорию. При ошибке пишет её в state и возвращает null.
     */
    private fun resolveInput(): AddProjectParams? {
        val currentState = _state.value
        val category = currentState.selectedCategory
        if (currentState.projectName.isBlank() || category == null) {
            _state.update {
                it.copy(
                    nameError = if (currentState.projectName.isBlank()) {
                        R.string.error_project_name_empty
                    } else {
                        null
                    },
                    categoryError = if (category == null) R.string.error_category_required else null
                )
            }
            return null
        }
        return AddProjectParams(
            name = currentState.projectName,
            category = category,
            targetRowCount = currentState.targetRowCount,
            patternId = currentState.patternId
        )
    }
}
