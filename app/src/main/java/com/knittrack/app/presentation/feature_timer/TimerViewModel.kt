package com.knittrack.app.presentation.feature_timer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knittrack.app.core.common.ErrorStringProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.model.SessionDraft
import com.knittrack.app.domain.repository.SettingsRepository
import com.knittrack.app.domain.service.SaveSessionParams
import com.knittrack.app.domain.service.SetProjectRowsParams
import com.knittrack.app.domain.service.TimerState
import com.knittrack.app.presentation.navigation.PROJECT_ID_ARG
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * ViewModel экрана счётчика: собирает State и раздаёт действия координаторам
 * сессии ([TimerSessionCoordinator]), прогресса ([ProjectProgressCoordinator]) и схемы ([TimerChart]).
 *
 * Ряды сессии живут в State и черновике, ряд схемы — в базе. «+1», «−» и сброс
 * меняют их на одно и то же число; если схему сдвинуть не удалось, счётчик возвращается.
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
            projectId = savedStateHandle.get<Long>(PROJECT_ID_ARG)
        )
    )
    val state: StateFlow<TimerContract.State> = _state.asStateFlow()

    private val _effect = Channel<TimerContract.Effect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private val chart = TimerChart(viewModelScope, _state, progressCoordinator, ::showError)

    /** Пока идёт, счётчик ещё не знает о прежней сессии. */
    private val resuming: Job

    /** Что сделать после сохранения, которое ждёт подтверждения времени. */
    private var afterConfirmedSave: () -> Unit = {}

    init {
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

        viewModelScope.launch {
            progressCoordinator.projects().collect { result ->
                when (result) {
                    is Result.Success -> {
                        _state.update { it.copy(projects = result.data).withProgress() }
                        chart.refreshIfReplaced()
                    }
                    is Result.Error -> {
                        Timber.e(result.error.cause, "Failed to load projects in TimerViewModel")
                        showError(result)
                    }
                }
            }
        }
        viewModelScope.launch {
            settingsRepository.hapticsEnabledFlow.collect { enabled -> _state.update { it.copy(hapticsEnabled = enabled) } }
        }
        viewModelScope.launch {
            settingsRepository.keepScreenOnFlow.collect { enabled -> _state.update { it.copy(keepScreenOn = enabled) } }
        }
        resuming = viewModelScope.launch { resumeSession() }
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
     * Единая точка входа для действий UI (MVI). Действие ждёт, пока восстановится прежняя
     * сессия: иначе «Старт» или «+1» сразу после запуска записали бы новую поверх неё.
     */
    fun onIntent(intent: TimerContract.Intent) {
        viewModelScope.launch {
            resuming.join()
            handle(intent)
        }
    }

    private fun handle(intent: TimerContract.Intent) {
        when (intent) {
            is TimerContract.Intent.Start -> handleStart()
            is TimerContract.Intent.Pause -> sessionCoordinator.pause()
            is TimerContract.Intent.Reset -> handleReset()
            is TimerContract.Intent.SaveSession -> saveSession(afterSaved = ::askForReview)
            is TimerContract.Intent.ConfirmTime -> confirmTime(intent.duration)
            is TimerContract.Intent.PostponeSaving -> _state.update { it.copy(doubtfulTime = null) }
            is TimerContract.Intent.IncrementRow -> moveRows(1)
            is TimerContract.Intent.DecrementRow -> moveRows(-1)
            is TimerContract.Intent.SetRows -> setRows(intent)
            is TimerContract.Intent.RefreshChart -> chart.refresh()
            is TimerContract.Intent.IncrementStitch -> chart.changeStitches(1)
            is TimerContract.Intent.DecrementStitch -> chart.changeStitches(-1)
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
        _state.update { it.copy(projectId = projectId).withProgress() }
        savedStateHandle[PROJECT_ID_ARG] = projectId
        chart.refresh()
    }

    /**
     * Меняет счётчик сессии на [delta] и двигает схему следом; ниже начала сессии не идёт.
     * Пока сессия сохраняется, её ряды уже посчитаны, поэтому нажатие пропускается целиком.
     */
    private fun moveRows(delta: Int) {
        val current = _state.value
        if (current.isSaving || current.rowCount + delta < 0) return
        addSessionRows(delta)
        chart.move(delta, onFailure = { addSessionRows(-delta) })
    }

    private fun addSessionRows(delta: Int) {
        _state.update { it.copy(rowCount = (it.rowCount + delta).coerceAtLeast(0)) }
        persistDraft()
    }

    /** Сначала возвращается схема: если это не удалось, сессия остаётся целой. Уход с экрана сброс не прерывает. */
    private fun handleReset() {
        val current = _state.value
        if (current.isSaving) return
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            withContext(NonCancellable) {
                when (val returned = chart.returnToSessionStart()) {
                    is Result.Success -> resetSession()
                    is Result.Error -> showError(returned)
                }
                _state.update { it.copy(isSaving = false) }
            }
        }
    }

    /** Пока число записывается, «+1» ждёт: иначе ряд посчитался бы от старого. */
    private fun setRows(intent: TimerContract.Intent.SetRows) {
        val current = _state.value
        val projectId = current.projectId?.let(ProjectId::createOrNull)
        if (current.isSaving || projectId == null) return
        val sessionRows = RowCount.createOrDefault(current.rowCount)
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val params = SetProjectRowsParams(projectId, intent.total, sessionRows, intent.repeat)
            val result = progressCoordinator.setRows(params)
            _state.update { it.copy(isSaving = false) }
            when (result) {
                is Result.Success -> addSessionRows(result.data.value - sessionRows.value)
                is Result.Error -> showError(result)
            }
        }
    }

    private suspend fun showError(result: Result.Error) {
        _effect.send(TimerContract.Effect.ShowError(errorStringProvider.getStringRes(result.error.code)))
    }

    /**
     * Сохраняет сессию, а если таймер похож на забытый, сначала останавливает его и спрашивает время.
     */
    private fun saveSession(afterSaved: () -> Unit) {
        val duration = Duration.create(_state.value.elapsedTime)
        if (!duration.looksForgotten) {
            storeSession(duration, afterSaved)
            return
        }
        sessionCoordinator.pause()
        afterConfirmedSave = afterSaved
        _state.update { it.copy(doubtfulTime = duration) }
    }

    /** Только после «Сохранить»: при смене проекта человек продолжает вязать. */
    private fun askForReview() {
        viewModelScope.launch {
            if (sessionCoordinator.isTimeForReview()) _effect.send(TimerContract.Effect.RequestReview)
        }
    }

    private fun confirmTime(duration: Duration) {
        _state.update { it.copy(doubtfulTime = null) }
        storeSession(duration, afterConfirmedSave)
    }

    /**
     * Записывает сессию с временем [duration]; [TimerContract.State.isSaving] ставится до запуска корутины.
     * Уход с экрана не разрывает запись и сброс: иначе та же сессия осталась бы на счётчике и записалась бы дважды.
     */
    private fun storeSession(duration: Duration, afterSaved: () -> Unit) {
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
                    duration = duration,
                    rowCount = RowCount.createOrDefault(currentState.rowCount)
                )
                val saved = withContext(NonCancellable) {
                    sessionCoordinator.saveSession(params).also { if (it is Result.Success) resetSession() }
                }
                ensureActive()
                handleSessionResult(saved, afterSaved)
            } finally {
                _state.update { it.copy(isSaving = false) }
            }
        }
    }

    private suspend fun handleSessionResult(result: Result<*>, afterSaved: () -> Unit) {
        when (result) {
            is Result.Success -> {
                _effect.send(TimerContract.Effect.SessionSaved)
                afterSaved()
            }
            is Result.Error -> {
                Timber.e(result.error.cause, "Failed to save session")
                showError(result)
            }
        }
    }
}
