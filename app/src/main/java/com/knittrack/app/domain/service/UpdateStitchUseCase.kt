package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.StitchCount
import com.knittrack.app.domain.repository.ProjectRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/**
 * Меняет счётчик петель текущего ряда, не ниже нуля. Отсчёт идёт от сохранённого
 * значения, а не от показанного на экране: иначе быстрые нажатия терялись бы.
 *
 * Без текущего ряда петли считать не от чего — [ErrorCode.STITCH_WITHOUT_ROW].
 */
class UpdateStitchUseCase @Inject constructor(
    private val projectRepository: ProjectRepository,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<UpdateStitchParams, Unit>(dispatcher) {

    override suspend fun execute(params: UpdateStitchParams): Result<Unit> =
        projectRepository.getProjectById(params.projectId).flatMap { project ->
            val rowId = project.progress.currentPatternRowId
            if (rowId == null) {
                Result.Error(AppError.ValidationError(ErrorCode.STITCH_WITHOUT_ROW))
            } else {
                val stitches = (project.progress.currentStitch.value + params.delta).coerceAtLeast(0)
                projectRepository.updateProjectProgress(project.id, rowId, StitchCount.create(stitches))
            }
        }
}
