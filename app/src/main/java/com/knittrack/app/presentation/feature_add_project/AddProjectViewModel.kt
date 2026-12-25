package com.knittrack.app.presentation.feature_add_project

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
    private val addProjectService: AddProjectService
) : ViewModel() {
    
    private val _state = MutableStateFlow(AddProjectContract.State())
    val state: StateFlow<AddProjectContract.State> = _state.asStateFlow()
    
    private val _effect = Channel<AddProjectContract.Effect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()
    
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
            targetRowCount = currentState.targetRowCount
        )
    }
}
