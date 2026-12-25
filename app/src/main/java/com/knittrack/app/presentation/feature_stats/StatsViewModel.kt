package com.knittrack.app.presentation.feature_stats

import com.knittrack.app.domain.entity.ProjectId

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knittrack.app.R
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.DailyStat
import com.knittrack.app.domain.service.GetProjectStatisticsService
import dagger.hilt.android.lifecycle.HiltViewModel
import timber.log.Timber
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** MVI-контракт экрана статистики. */
object StatsContract {
    /** Состояние экрана статистики. */
    data class State(
        val dailyStats: List<DailyStat> = emptyList(),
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

/** ViewModel статистики по дням. */
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val getProjectStatisticsService: GetProjectStatisticsService,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val projectId: Long? = savedStateHandle.get<Long>("projectId")
    private var loadJob: Job? = null

    private val _state = MutableStateFlow(StatsContract.State())
    val state: StateFlow<StatsContract.State> = _state.asStateFlow()

    init {
        loadStats()
    }

    private fun loadStats() {
        val id = projectId
        if (id == null) {
            Timber.w("StatsViewModel started without projectId")
            _state.update {
                it.copy(isLoading = false, errorRes = R.string.error_load_stats)
            }
            return
        }

        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorRes = null) }
            
            when (val result = getProjectStatisticsService(ProjectId.create(id))) {
                is Result.Success -> _state.update {
                    it.copy(dailyStats = result.data, isLoading = false)
                }
                is Result.Error -> {
                    Timber.e(result.error.cause, "Failed to load daily stats for project $id")
                    _state.update {
                        it.copy(isLoading = false, errorRes = R.string.error_load_stats)
                    }
                }
            }
        }
    }

    /**
     * Единая точка входа для действий UI (MVI).
     */
    fun onAction(action: StatsContract.Action) {
        when (action) {
            is StatsContract.Action.Retry -> retry()
        }
    }

    /**
     * Повторная попытка загрузки — вызывается через [onAction].
     * Сбрасывает errorRes и перезапускает подписку.
     */
    private fun retry() {
        _state.update { it.copy(isLoading = true, errorRes = null) }
        loadStats()
    }
}
