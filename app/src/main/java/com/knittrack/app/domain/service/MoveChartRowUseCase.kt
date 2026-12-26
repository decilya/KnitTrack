package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.StitchCount
import com.knittrack.app.domain.repository.PatternRepository
import com.knittrack.app.domain.repository.ProjectRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/**
 * Сдвиг по схеме вслед за счётчиком рядов.
 *
 * @property projectId Проект.
 * @property delta На сколько рядов изменился счётчик; отрицательное — назад.
 * @property knittedRows Сколько рядов в проекте после изменения.
 */
data class MoveChartRowParams(
    val projectId: ProjectId,
    val delta: Int,
    val knittedRows: RowCount
)

/** Двигает текущий ряд схемы вместе со счётчиком; без схемы ничего не делает. Счёт петель начинается заново. */
class MoveChartRowUseCase @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val patternRepository: PatternRepository,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<MoveChartRowParams, Unit>(dispatcher) {

    override suspend fun execute(params: MoveChartRowParams): Result<Unit> =
        projectRepository.getProjectById(params.projectId).flatMap { project -> move(project, params) }

    private suspend fun move(project: Project, params: MoveChartRowParams): Result<Unit> {
        val patternId = project.progress.patternId ?: return Result.Success(Unit)
        return patternRepository.getPatternById(patternId).flatMap { pattern ->
            val row = project.progress.rowAfterMove(pattern.content.rows, params.delta, params.knittedRows)
            projectRepository.updateProjectProgress(project.id, row, StitchCount.ZERO)
        }
    }
}
