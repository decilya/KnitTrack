package com.knittrack.app.presentation.feature_projects

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.canOpenPatternEditor
import com.knittrack.app.domain.service.GetAllProjectsService
import com.knittrack.app.R
import com.knittrack.app.presentation.common.labelRes
import dagger.hilt.android.lifecycle.HiltViewModel
import timber.log.Timber
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * MVI-контракт экрана списка проектов.
 */
object ProjectsContract {

    /** Что создаётся из списка. */
    enum class AddMode { PROJECT, PATTERN }

    /**
     * UI-модель проекта для отображения в списке.
     *
     * Содержит только то, что нужно экрану. Domain-сущность [Project]
     * не покидает Data/Domain слои.
     */
    data class ProjectUiModel(
        val id: Long,
        val name: String,
        val isUntitled: Boolean,
        @StringRes val categoryRes: Int,
        val totalRows: Int = 0,
        val targetRowCount: Int? = null,
        val patternId: Long? = null,
        val canOpenPatternEditor: Boolean = false
    )

    /** Состояние списка. */
    data class State(
        val projects: List<ProjectUiModel> = emptyList(),
        val isLoading: Boolean = true,
        /** @StringRes id сообщения об ошибке. null — ошибки нет. */
        val errorRes: Int? = null
    )

    /** Действия пользователя. */
    sealed class Action {
        /** Повторная попытка загрузки после ошибки. */
        object Retry : Action()
    }
}

/**
 * ViewModel экрана списка проектов.
 *
 * Загружает проекты через [GetAllProjectsService]. После первого эмита (успех или ошибка)
 * выставляет `isLoading = false`.
 */
@HiltViewModel
class ProjectsListViewModel @Inject constructor(
    private val getAllProjectsService: GetAllProjectsService
) : ViewModel() {

    private val _state = MutableStateFlow(ProjectsContract.State())
    val state: StateFlow<ProjectsContract.State> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadProjects()
    }

    /**
     * Подписывается на поток проектов. Первый эмит (успех или ошибка) снимает
     * `isLoading`, чтобы UI показал список или EmptyState.
     */
    private fun loadProjects() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            getAllProjectsService(Unit).collect { result ->
                when (result) {
                    is Result.Success -> {
                        val uiProjects = result.data.map { it.toUiModel() }
                        _state.update { it.copy(projects = uiProjects, isLoading = false, errorRes = null) }
                    }
                    is Result.Error -> {
                        Timber.e(result.error.cause, "Failed to load projects")
                        _state.update {
                            it.copy(
                                isLoading = false,
                                errorRes = R.string.error_load_projects
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Единая точка входа для действий UI (MVI).
     */
    fun onAction(action: ProjectsContract.Action) {
        when (action) {
            is ProjectsContract.Action.Retry -> retry()
        }
    }

    /**
     * Повторная попытка загрузки — вызывается через [onAction].
     * Сбрасывает errorRes и перезапускает подписку.
     */
    private fun retry() {
        _state.update { it.copy(isLoading = true, errorRes = null) }
        loadProjects()
    }

    /**
     * Маппит Domain-сущность [Project] в UI-модель.
     */
    private fun Project.toUiModel(): ProjectsContract.ProjectUiModel =
        ProjectsContract.ProjectUiModel(
            id = id.value,
            name = name.value,
            isUntitled = name == ProjectName.DEFAULT,
            categoryRes = category.labelRes,
            totalRows = totals.rows.value,
            targetRowCount = totals.targetRows?.value,
            patternId = progress.patternId?.value,
            canOpenPatternEditor = canOpenPatternEditor()
        )
}
