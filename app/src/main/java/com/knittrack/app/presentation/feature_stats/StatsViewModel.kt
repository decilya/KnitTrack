package com.knittrack.app.presentation.feature_stats

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knittrack.app.R
import com.knittrack.app.core.common.ErrorStringProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.model.ProjectStatistics
import com.knittrack.app.domain.repository.SessionRepository
import com.knittrack.app.domain.service.CorrectSessionService
import com.knittrack.app.domain.service.GetProjectStatisticsService
import com.knittrack.app.domain.service.SessionCorrection
import com.knittrack.app.presentation.navigation.PROJECT_ID_ARG
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

/** MVI-контракт экрана статистики. */
object StatsContract {
    /**
     * Состояние экрана статистики.
     *
     * @property errorRes Почему статистики нет; null — ошибки нет.
     * @property edited Сессия, открытая на правку.
     */
    data class State(
        val statistics: ProjectStatistics = ProjectStatistics(),
        val isLoading: Boolean = true,
        @param:StringRes val errorRes: Int? = null,
        val edited: Session? = null
    )

    /** Действия пользователя. */
    sealed class Action {
        /** Повторная попытка загрузки после ошибки. */
        data object Retry : Action()

        /** Открыть правку сессии; null — закрыть. */
        data class Edit(val session: Session?) : Action()

        /** Сохранить исправленные время и ряды. */
        data class Correct(val session: Session, val duration: Duration, val rows: RowCount) : Action()

        /** Удалить сессию, пользователь уже подтвердил. */
        data class Delete(val session: Session) : Action()
    }
}

/** ViewModel статистики: дни проекта, правка и удаление сессий. */
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val getProjectStatisticsService: GetProjectStatisticsService,
    private val correctSession: CorrectSessionService,
    private val sessionRepository: SessionRepository,
    private val errorStringProvider: ErrorStringProvider,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val projectId = savedStateHandle.get<Long>(PROJECT_ID_ARG)?.let(ProjectId::createOrNull)
    private var loadJob: Job? = null

    private val _state = MutableStateFlow(StatsContract.State())
    val state: StateFlow<StatsContract.State> = _state.asStateFlow()

    private val _errors = Channel<Int>(Channel.BUFFERED)

    /** Почему не удалось исправить или удалить сессию: id строк. */
    val errors: Flow<Int> = _errors.receiveAsFlow()

    init {
        loadStats()
    }

    /** Единая точка входа для действий UI (MVI). */
    fun onAction(action: StatsContract.Action) {
        when (action) {
            is StatsContract.Action.Retry -> {
                _state.update { it.copy(isLoading = true, errorRes = null) }
                loadStats()
            }
            is StatsContract.Action.Edit -> _state.update { it.copy(edited = action.session) }
            is StatsContract.Action.Correct -> change {
                correctSession(SessionCorrection(action.session, action.duration, action.rows))
            }
            is StatsContract.Action.Delete -> change { sessionRepository.deleteSession(action.session.id) }
        }
    }

    /** Окно закрывается сразу, поэтому второе нажатие не выполнит правку дважды. */
    private fun change(operation: suspend () -> Result<Unit>) {
        _state.update { it.copy(edited = null) }
        viewModelScope.launch {
            val result = operation()
            if (result is Result.Error) _errors.send(errorStringProvider.getStringRes(result.error.code))
            loadStats()
        }
    }

    private fun loadStats() {
        val id = projectId
        if (id == null) {
            Timber.w("StatsViewModel started without projectId")
            _state.update { it.copy(isLoading = false, errorRes = R.string.error_load_stats) }
            return
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            when (val result = getProjectStatisticsService(id)) {
                is Result.Success -> _state.update { it.copy(statistics = result.data, isLoading = false) }
                is Result.Error -> {
                    Timber.e(result.error.cause, "Failed to load daily stats for project %d", id.value)
                    _state.update { it.copy(isLoading = false, errorRes = R.string.error_load_stats) }
                }
            }
        }
    }
}
