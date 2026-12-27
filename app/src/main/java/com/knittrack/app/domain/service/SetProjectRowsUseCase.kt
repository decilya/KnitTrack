package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.RowRepeat
import com.knittrack.app.domain.repository.ProjectRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/**
 * Сколько рядов на самом деле связано.
 *
 * @property total Ряды проекта вместе с идущей сессией.
 * @property sessionRows Ряды идущей сессии, ещё не сохранённые.
 * @property repeat Через сколько рядов повторяется узор; null — повтор не считают.
 */
data class SetProjectRowsParams(
    val projectId: ProjectId,
    val total: RowCount,
    val sessionRows: RowCount,
    val repeat: RowRepeat?
)

/**
 * Ставит проекту нужное число рядов и повтор узора.
 *
 * Меняются сохранённые ряды. Идущая сессия уступает, только если её рядов больше,
 * чем связано всего. Возвращает, сколько рядов в ней осталось.
 */
class SetProjectRowsUseCase @Inject constructor(
    private val projectRepository: ProjectRepository,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<SetProjectRowsParams, RowCount>(dispatcher) {

    override suspend fun execute(params: SetProjectRowsParams): Result<RowCount> {
        val sessionRows = minOf(params.sessionRows.value, params.total.value)
        val savedRows = RowCount.create(params.total.value - sessionRows)
        return projectRepository.setRows(params.projectId, savedRows, params.repeat)
            .map { RowCount.create(sessionRows) }
    }
}
