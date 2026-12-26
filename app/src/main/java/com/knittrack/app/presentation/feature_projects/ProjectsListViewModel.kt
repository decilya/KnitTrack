package com.knittrack.app.presentation.feature_projects

import com.knittrack.app.domain.service.DeleteProjectService
import com.knittrack.app.domain.service.CountProjectSessionsService
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.channels.Channel
import com.knittrack.app.domain.service.GetAllPatternSummariesService
import com.knittrack.app.domain.service.AttachPatternService
import com.knittrack.app.domain.service.AttachPatternParams
import com.knittrack.app.domain.model.PatternSummary
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.PatternId
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectName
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
        val patternName: String? = null
    )

    /** Проект, удаление которого ждёт подтверждения, и сколько сессий пропадёт. */
    data class ProjectDeletion(val project: ProjectUiModel, val sessionCount: Int)

    /** Состояние списка. */
    data class State(
        val projects: List<ProjectUiModel> = emptyList(),
        val patterns: List<PatternSummary> = emptyList(),
        val isLoading: Boolean = true,
        /** @StringRes id сообщения об ошибке. null — ошибки нет. */
        val errorRes: Int? = null,
        val deletion: ProjectDeletion? = null
    )

    /** Действия пользователя. */
    sealed class Action {
        /** Повторная попытка загрузки после ошибки. */
        object Retry : Action()

        /** Привязать схему к проекту; null — отвязать. */
        data class AttachPattern(val projectId: ProjectId, val patternId: PatternId?) : Action()

        /** Спросить, удалять ли проект. */
        data class RequestDeletion(val project: ProjectUiModel) : Action()

        /** Удалить проект, о котором спросили. */
        data object ConfirmDeletion : Action()

        /** Оставить проект. */
        data object CancelDeletion : Action()
    }

    /** Одноразовые события экрана. */
    sealed class Effect {
        /** Показать сообщение об ошибке. */
        data class ShowError(@StringRes val messageResId: Int) : Effect()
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
    private val getAllProjectsService: GetAllProjectsService,
    private val getAllPatternSummaries: GetAllPatternSummariesService,
    private val attachPatternService: AttachPatternService,
    private val countSessions: CountProjectSessionsService,
    private val deleteProject: DeleteProjectService
) : ViewModel() {

    private val _state = MutableStateFlow(ProjectsContract.State())
    val state: StateFlow<ProjectsContract.State> = _state.asStateFlow()

    private val _effect = Channel<ProjectsContract.Effect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var loadJob: Job? = null

    init {
        loadProjects()
    }

    /**
     * Подписывается на проекты и схемы. Первый эмит (успех или ошибка) снимает
     * `isLoading`, чтобы UI показал список или EmptyState.
     */
    private fun loadProjects() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            combine(getAllProjectsService(Unit), getAllPatternSummaries(Unit), ::Pair)
                .collect { (projects, patterns) -> show(projects, patterns) }
        }
    }

    /** Без списка схем проекты остаются на экране, просто без названий схем. */
    private fun show(projects: Result<List<Project>>, patterns: Result<List<PatternSummary>>) {
        val summaries = when (patterns) {
            is Result.Success -> patterns.data
            is Result.Error -> {
                Timber.e(patterns.error.cause, "Failed to load patterns")
                emptyList()
            }
        }
        when (projects) {
            is Result.Success -> {
                val uiProjects = projects.data.map { it.toUiModel(summaries) }
                _state.update {
                    it.copy(projects = uiProjects, patterns = summaries, isLoading = false, errorRes = null)
                }
            }
            is Result.Error -> {
                Timber.e(projects.error.cause, "Failed to load projects")
                _state.update { it.copy(isLoading = false, errorRes = R.string.error_load_projects) }
            }
        }
    }

    /**
     * Единая точка входа для действий UI (MVI).
     */
    fun onAction(action: ProjectsContract.Action) {
        when (action) {
            is ProjectsContract.Action.Retry -> retry()
            is ProjectsContract.Action.AttachPattern -> attachPattern(action)
            is ProjectsContract.Action.RequestDeletion -> requestDeletion(action.project)
            is ProjectsContract.Action.ConfirmDeletion -> confirmDeletion()
            is ProjectsContract.Action.CancelDeletion -> _state.update { it.copy(deletion = null) }
        }
    }

    private fun attachPattern(action: ProjectsContract.Action.AttachPattern) {
        viewModelScope.launch {
            val result = attachPatternService(AttachPatternParams(action.projectId, action.patternId))
            if (result is Result.Error) showError(result, R.string.error_attach_pattern)
        }
    }

    /** Без числа теряемых сессий вопрос не задаётся: согласие было бы вслепую. */
    private fun requestDeletion(project: ProjectsContract.ProjectUiModel) {
        viewModelScope.launch {
            when (val sessions = countSessions(ProjectId.create(project.id))) {
                is Result.Success ->
                    _state.update { it.copy(deletion = ProjectsContract.ProjectDeletion(project, sessions.data)) }
                is Result.Error -> showError(sessions, R.string.error_project_delete)
            }
        }
    }

    private fun confirmDeletion() {
        val deletion = _state.value.deletion ?: return
        _state.update { it.copy(deletion = null) }
        viewModelScope.launch {
            val result = deleteProject(ProjectId.create(deletion.project.id))
            if (result is Result.Error) showError(result, R.string.error_project_delete)
        }
    }

    private suspend fun showError(result: Result.Error, @StringRes message: Int) {
        Timber.e(result.error.cause, "Project action failed")
        _effect.send(ProjectsContract.Effect.ShowError(message))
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
    private fun Project.toUiModel(patterns: List<PatternSummary>): ProjectsContract.ProjectUiModel =
        ProjectsContract.ProjectUiModel(
            id = id.value,
            name = name.value,
            isUntitled = name == ProjectName.DEFAULT,
            categoryRes = category.labelRes,
            totalRows = totals.rows.value,
            targetRowCount = totals.targetRows?.value,
            patternId = progress.patternId?.value,
            patternName = patterns.firstOrNull { it.id == progress.patternId }?.name?.value
        )
}
