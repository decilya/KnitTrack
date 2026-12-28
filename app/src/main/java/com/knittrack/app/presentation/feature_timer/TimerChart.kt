package com.knittrack.app.presentation.feature_timer

import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.service.MoveChartRowParams
import com.knittrack.app.domain.service.UpdateStitchParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Схема открытого проекта на экране счётчика: загружается и сдвигается следом за рядами.
 *
 * @property scope Живёт вместе с экраном.
 * @property state State экрана; отсюда меняется только сама схема.
 * @property showError Показывает сбой пользователю.
 */
internal class TimerChart(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<TimerContract.State>,
    private val progress: ProjectProgressCoordinator,
    private val showError: suspend (Result.Error) -> Unit
) {
    private var loading: Job? = null

    /** Перечитывает схему, если к проекту привязана уже другая. */
    fun refreshIfReplaced() {
        if (attachedId() != state.value.chart?.id) refresh()
    }

    /** Перечитывает схему открытого проекта; схема другого проекта убирается сразу. */
    fun refresh() {
        loading?.cancel()
        val patternId = attachedId()
        state.update { current -> current.copy(chart = current.chart?.takeIf { it.id == patternId }) }
        if (patternId == null) return
        loading = scope.launch {
            when (val result = progress.chart(patternId)) {
                is Result.Success -> state.update { it.copy(chart = result.data) }
                is Result.Error -> showError(result)
            }
        }
    }

    /** Сдвигает схему на [delta] рядов. */
    fun move(delta: Int, onFailure: () -> Unit) {
        val current = state.value
        val projectId = current.projectId?.let(ProjectId::createOrNull) ?: return
        val params = MoveChartRowParams(projectId, delta, RowCount.createOrDefault(current.knittedRows))
        scope.launch {
            val result = progress.moveChart(params)
            if (result is Result.Error) {
                onFailure()
                showError(result)
            }
        }
    }

    /** Возвращает схему туда, где она была до начала сессии. */
    suspend fun returnToSessionStart(): Result<Unit> {
        val current = state.value
        val projectId = current.projectId?.let(ProjectId::createOrNull)
        if (projectId == null || current.rowCount == 0) return Result.Success(Unit)
        val rowsBefore = RowCount.createOrDefault(current.savedRowCount)
        return progress.moveChart(MoveChartRowParams(projectId, -current.rowCount, rowsBefore))
    }

    /** Меняет счёт петель в текущем ряду на [delta]. */
    fun changeStitches(delta: Int) {
        val projectId = state.value.projectId?.let(ProjectId::createOrNull) ?: return
        scope.launch {
            val result = progress.updateStitch(UpdateStitchParams(projectId, delta))
            if (result is Result.Error) showError(result)
        }
    }

    private fun attachedId(): PatternId? = state.value.project?.progress?.patternId
}
