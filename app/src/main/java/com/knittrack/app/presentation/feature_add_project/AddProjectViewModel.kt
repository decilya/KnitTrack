package com.knittrack.app.presentation.feature_add_project

import com.knittrack.app.domain.service.UpdateProjectParams
import com.knittrack.app.domain.service.UpdateProjectService
import com.knittrack.app.domain.service.GetProjectByIdService
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.Project
import androidx.lifecycle.SavedStateHandle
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

/** MVI-контракт формы проекта: создание и правка. */
object AddProjectContract {
    /** Состояние формы. */
    data class State(
        val isEditing: Boolean = false,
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
        /** Нажато «Сохранить и заполнить карточку». */
        object SaveAndFillCard : Intent()
    }
    
    /** Одноразовые события экрана. */
    sealed class Effect {
        /** Проект сохранён. */
        object ProjectSaved : Effect()
        /** Новый проект сохранён, пора заполнять его карточку. */
        data class OpenCard(val projectId: ProjectId) : Effect()
        /** Показать сообщение об ошибке. */
        data class ShowError(@StringRes val messageResId: Int) : Effect()
    }
}

/** ViewModel формы проекта. С projectId в маршруте правит этот проект, без него создаёт новый. */
@HiltViewModel
class AddProjectViewModel @Inject constructor(
    private val addProjectService: AddProjectService,
    private val updateProjectService: UpdateProjectService,
    private val getProjectById: GetProjectByIdService,
    private val getAllPatternSummaries: GetAllPatternSummariesService,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val editedId = savedStateHandle.get<Long>("projectId")?.let(ProjectId::createOrNull)
    
    private val _state = MutableStateFlow(AddProjectContract.State(isEditing = editedId != null))
    val state: StateFlow<AddProjectContract.State> = _state.asStateFlow()
    
    private val _effect = Channel<AddProjectContract.Effect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()
    
    init {
        observePatterns()
        editedId?.let(::loadProject)
    }

    private fun loadProject(id: ProjectId) {
        viewModelScope.launch {
            when (val result = getProjectById(id)) {
                is Result.Success -> _state.update { it.filledFrom(result.data) }
                is Result.Error -> {
                    Timber.e(result.error.cause, "Failed to load project for editing")
                    _effect.send(AddProjectContract.Effect.ShowError(R.string.error_project_not_found))
                }
            }
        }
    }

    /** Безымянный проект открывается с пустым названием: служебное имя человек не вводил. */
    private fun AddProjectContract.State.filledFrom(project: Project) = copy(
        projectName = if (project.name == ProjectName.DEFAULT) "" else project.name.value,
        selectedCategory = project.category,
        targetRowCount = project.totals.targetRows?.value
    )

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
            is AddProjectContract.Intent.SaveProject -> submit { AddProjectContract.Effect.ProjectSaved }
            is AddProjectContract.Intent.SaveAndFillCard -> submit(AddProjectContract.Effect::OpenCard)
        }
    }
    
    /** Сохраняет проект; что показать после, решает [onSaved]. */
    private fun submit(onSaved: (ProjectId) -> AddProjectContract.Effect) {
        if (_state.value.isSaving) return
        val params = resolveInput() ?: return
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                val effect = when (val result = save(params)) {
                    is Result.Success -> onSaved(result.data)
                    is Result.Error -> AddProjectContract.Effect.ShowError(R.string.error_project_save)
                }
                _effect.send(effect)
            } finally {
                _state.update { it.copy(isSaving = false) }
            }
        }
    }

    private suspend fun save(params: AddProjectParams): Result<ProjectId> =
        if (editedId == null) {
            addProjectService(params)
        } else {
            updateProjectService(UpdateProjectParams(editedId, params.name, params.category, params.targetRowCount))
                .map { editedId }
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
