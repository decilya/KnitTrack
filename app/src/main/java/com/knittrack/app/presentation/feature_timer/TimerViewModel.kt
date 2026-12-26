package com.knittrack.app.presentation.feature_timer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knittrack.app.core.common.ErrorStringProvider
import com.knittrack.app.domain.service.TimerState
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.StitchCount
import com.knittrack.app.domain.model.SessionDraft
import com.knittrack.app.domain.repository.SettingsRepository
import com.knittrack.app.domain.service.SaveSessionParams
import dagger.hilt.android.lifecycle.HiltViewModel
import timber.log.Timber
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel экрана таймера.
 *
 * - [TimerSessionCoordinator] — start/pause/reset/save + elapsedTime/state.
 * - [ProjectProgressCoordinator] — projects flow + markNext.
 * - [SavedStateHandle] — projectId открытого экрана (process death).
 * - [SettingsRepository] — включена ли вибрация счётчика.
 *
 * SRP: TimerViewModel — **оркестратор**: собирает State через combine,
 * диспетчит Intent'ы, держит guards (isSaving / isMarkingRow).
 *
 * Два независимых счётчика (KnitCompanion-like UX):
 * - [TimerContract.State.rowCount] — локальный счётчик сессии
 *   (в незавершённой сессии, идёт в `SaveSessionParams.rowCount`);
 * - [TimerContract.State.currentPatternRowNumber] — текущий ряд по схеме
 *   (в БД через [ProjectProgressCoordinator.markNext]).
 *
 * Защита от double-save/double-tap: флаги [TimerContract.State.isSaving]
 * и [TimerContract.State.isMarkingRow] устанавливаются синхронно в
 * [onIntent] до запуска корутины.
 */
@HiltViewModel
class TimerViewModel @Inject constructor(
    private val sessionCoordinator: TimerSessionCoordinator,
    private val progressCoordinator: ProjectProgressCoordinator,
    private val savedStateHandle: SavedStateHandle,
    private val errorStringProvider: ErrorStringProvider,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _state = MutableStateFlow(
        TimerContract.State(
            projectId = savedStateHandle.get<Long>("projectId")
        )
    )
    val state: StateFlow<TimerContract.State> = _state.asStateFlow()

    private val _effect = Channel<TimerContract.Effect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    init {
        // combine: elapsedTime + status из sessionCoordinator.
        //
        // ВАЖНО: не читать _state.value в combine-лямбде и не делать
        // _state.value = it в collect. combine-эмиссии и onIntent-апдейты
        // конкурируют: чтение снимка + полная замена затирают конкурентные
        // _state.update { } (rowCount, isSaving, projects и т.д.) — race.
        // Безопасно только _state.update { current -> current.copy(...) } —
        // CAS по контракту MutableStateFlow, non-flow поля сохраняются.
        viewModelScope.launch {
            combine(
                sessionCoordinator.elapsedTime,
                sessionCoordinator.state,
            ) { elapsed, status -> elapsed to status }
                .collect { (elapsed, status) ->
                    val startTimestamp = sessionCoordinator.sessionStartTime
                    _state.update { current ->
                        current.copy(
                            elapsedTime = elapsed,
                            status = status,
                            startTimestamp = startTimestamp,
                        )
                    }
                }
        }

        // Подписка на поток проектов — обновление State (targetRowCount, currentPatternRowNumber).
        viewModelScope.launch {
            progressCoordinator.projects().collect { result ->
                when (result) {
                    is Result.Success -> _state.update { currentState ->
                        val selected = result.data.find { it.id.value == currentState.projectId }
                        currentState.copy(projects = result.data).withProgressOf(selected)
                    }
                    is Result.Error -> {
                        Timber.e(result.error.cause, "Failed to load projects in TimerViewModel")
                        _effect.send(TimerContract.Effect.ShowError(errorStringProvider.getStringRes(result.error.code)))
                    }
                }
            }
        }
        viewModelScope.launch {
            settingsRepository.hapticsEnabledFlow.collect { enabled -> _state.update { it.copy(hapticsEnabled = enabled) } }
        }
        viewModelScope.launch { resumeSession() }
    }

    /**
     * Подхватывает незавершённую сессию. Она принадлежит проекту, в котором
     * начата, поэтому открытие таймера другого проекта — это смена проекта.
     */
    private suspend fun resumeSession() {
        val draft = sessionCoordinator.restoredDraft() ?: return
        val requestedProjectId = _state.value.projectId
        _state.update {
            it.copy(
                rowCount = draft.rowCount.value,
                elapsedTime = sessionCoordinator.elapsedTime.value,
                status = sessionCoordinator.state.value,
                startTimestamp = sessionCoordinator.sessionStartTime
            )
        }
        applyProject(draft.projectId.value)
        if (requestedProjectId != null) switchProject(requestedProjectId)
    }

    /**
     * Единая точка входа для действий UI (MVI).
     */
    fun onIntent(intent: TimerContract.Intent) {
        when (intent) {
            is TimerContract.Intent.Start -> handleStart()
            is TimerContract.Intent.Pause -> sessionCoordinator.pause()
            is TimerContract.Intent.Reset -> viewModelScope.launch { resetSession() }
            is TimerContract.Intent.SaveSession -> saveSession()
            is TimerContract.Intent.IncrementRow -> handleIncrementRow()
            is TimerContract.Intent.DecrementRow -> handleDecrementRow()
            is TimerContract.Intent.MarkNextPatternRow -> handleMarkNextPatternRow()
            is TimerContract.Intent.IncrementStitch -> handleIncrementStitch()
            is TimerContract.Intent.DecrementStitch -> handleDecrementStitch()
        }
    }

    /**
     * Запуск таймера: guard на выбранный проект.
     */
    private fun handleStart() {
        if (_state.value.projectId == null) {
            sendEffect(TimerContract.Effect.NavigateToProjects)
            return
        }
        startSession()
    }

    private fun startSession() {
        sessionCoordinator.start()
        persistDraft()
        sendEffect(TimerContract.Effect.TimerStarted)
    }

    private suspend fun resetSession() {
        _state.update { it.copy(rowCount = 0) }
        sessionCoordinator.reset()
    }

    /** Запоминает владельца сессии и ряды; сбой записи логирует хранилище. */
    private fun persistDraft() {
        val current = _state.value
        val projectId = current.projectId?.let(ProjectId::createOrNull) ?: return
        val draft = SessionDraft(projectId, RowCount.createOrDefault(current.rowCount))
        viewModelScope.launch { sessionCoordinator.saveDraft(draft) }
    }

    private fun sendEffect(effect: TimerContract.Effect) {
        viewModelScope.launch { _effect.send(effect) }
    }

    /**
     * Смена проекта. Накопленная сессия принадлежит прежнему проекту: она
     * сохраняется до переключения, а не переписывается на новый.
     */
    private fun switchProject(newProjectId: Long) {
        val current = _state.value
        if (newProjectId == current.projectId || current.isSaving) return
        if (current.hasSession) saveAndSwitch(newProjectId) else applyProject(newProjectId)
    }

    private fun saveAndSwitch(newProjectId: Long) {
        val wasRunning = _state.value.status == TimerState.RUNNING
        saveSession(afterSaved = {
            applyProject(newProjectId)
            if (wasRunning) startSession()
        })
    }

    private fun applyProject(projectId: Long) {
        val selectedProject = _state.value.projects.find { it.id.value == projectId }
        _state.update { it.copy(projectId = projectId).withProgressOf(selectedProject) }
        savedStateHandle["projectId"] = projectId
    }

    /**
     * Инкремент локального счётчика сессии.
     * НЕ обновляет currentPatternRowNumber — это отдельный счётчик (One-Tap Marker).
     */
    private fun handleIncrementRow() {
        _state.update { it.copy(rowCount = it.rowCount + 1) }
        persistDraft()
    }

    /**
     * Декремент локального счётчика сессии, не ниже нуля.
     */
    private fun handleDecrementRow() {
        _state.update { it.copy(rowCount = (it.rowCount - 1).coerceAtLeast(0)) }
        persistDraft()
    }

    /**
     * Отметка следующего ряда схемы (One-Tap Marker).
     *
     * Guard [TimerContract.State.isMarkingRow] — синхронно до launch.
     * Guard [resolveProjectIdForMarking] — без projectId не вызываем.
     */
    private fun handleMarkNextPatternRow() {
        if (_state.value.isMarkingRow) return
        val projectId = resolveProjectIdForMarking() ?: return
        _state.update { it.copy(isMarkingRow = true) }
        viewModelScope.launch {
            try {
                when (val result = progressCoordinator.markNext(projectId)) {
                    is Result.Success -> _state.update {
                        it.copy(currentPatternRowNumber = result.data.value)
                    }
                    is Result.Error -> _effect.send(
                        TimerContract.Effect.ShowError(errorStringProvider.getStringRes(result.error.code))
                    )
                }
            } finally {
                _state.update { it.copy(isMarkingRow = false) }
            }
        }
    }

    /**
     * ProjectId выбранного проекта (или null).
     */
    private fun resolveProjectIdForMarking(): ProjectId? {
        val projectIdValue = _state.value.projectId ?: return null
        return ProjectId.createOrNull(projectIdValue)
    }

    /** Переносит в State прогресс проекта; без проекта — пустой прогресс. */
    private fun TimerContract.State.withProgressOf(project: Project?): TimerContract.State = copy(
        savedRowCount = (project?.totals?.rows ?: RowCount.ZERO).value,
        targetRowCount = project?.totals?.targetRows?.value,
        currentStitch = (project?.progress?.currentStitch ?: StitchCount.ZERO).value,
        currentPatternRowNumber = project?.progress
            ?.takeIf { it.currentPatternRowId != null }
            ?.currentRowNumber?.value
    )

    private fun handleIncrementStitch() {
        val projectId = _state.value.projectId ?: return
        val current = _state.value.currentStitch
        updateStitch(projectId, current + 1)
    }

    private fun handleDecrementStitch() {
        val projectId = _state.value.projectId ?: return
        val current = _state.value.currentStitch
        if (current > 0) {
            updateStitch(projectId, current - 1)
        }
    }

    private fun updateStitch(projectIdValue: Long, newStitchValue: Int) {
        val projectId = ProjectId.createOrDefault(projectIdValue)
        viewModelScope.launch {
            val result = progressCoordinator.updateStitch(projectId, StitchCount.createOrDefault(newStitchValue))
            if (result is Result.Error) {
                _effect.send(TimerContract.Effect.ShowError(errorStringProvider.getStringRes(result.error.code)))
            }
        }
    }

    /**
     * Сохранение сессии.
     *
     * Guard [TimerContract.State.isSaving] — синхронно до launch.
     * Длительность берётся из монотонного elapsedTime (устойчиво к NTP-сдвигу).
     */
    private fun saveSession(afterSaved: () -> Unit = {}) {
        val currentState = _state.value
        if (currentState.isSaving) return
        val projectId = currentState.projectId
        if (projectId == null) {
            sendEffect(TimerContract.Effect.NavigateToProjects)
            return
        }

        _state.update { it.copy(isSaving = true) }

        viewModelScope.launch {
            try {
                val params = SaveSessionParams(
                    projectId = ProjectId.createOrDefault(projectId),
                    startTimestamp = currentState.startTimestamp.takeIf { currentState.elapsedTime > 0L },
                    duration = Duration.create(currentState.elapsedTime),
                    rowCount = RowCount.createOrDefault(currentState.rowCount)
                )
                handleSessionResult(sessionCoordinator.saveSession(params), afterSaved)
            } finally {
                _state.update { it.copy(isSaving = false) }
            }
        }
    }

    private suspend fun handleSessionResult(result: Result<*>, afterSaved: () -> Unit) {
        when (result) {
            is Result.Success -> {
                _effect.send(TimerContract.Effect.SessionSaved)
                resetSession()
                afterSaved()
            }
            is Result.Error -> {
                Timber.e(result.error.cause, "Failed to save session")
                _effect.send(TimerContract.Effect.ShowError(errorStringProvider.getStringRes(result.error.code)))
            }
        }
    }
}
