package com.knittrack.app.domain.service

import com.knittrack.app.core.common.ErrorCode

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.StitchCount
import com.knittrack.app.domain.model.MarkResult
import com.knittrack.app.domain.repository.ProjectRepository
import javax.inject.Inject

/** Отмечает ряд схемы текущим рядом проекта. */
class RowMarkService @Inject constructor(
    private val projectRepository: ProjectRepository
) {

    /**
     * @return [MarkResult.Added] или [MarkResult.AlreadyExists]; ошибка, если [pattern] не привязана
     *   к проекту, [row] не из неё или запись не удалась.
     */
    suspend fun markRow(project: Project, pattern: Pattern, row: PatternRow): Result<MarkResult> =
        project.progress.markRow(row).flatMap { mark ->
            when (mark) {
                is MarkResult.AlreadyExists -> Result.Success(mark)
                is MarkResult.Added -> saveRow(project, pattern, row).map { mark }
            }
        }

    private suspend fun saveRow(project: Project, pattern: Pattern, row: PatternRow): Result<Unit> =
        if (pattern.id != project.progress.patternId || pattern.content.findRowById(row.id) == null) {
            Result.Error(AppError.ValidationError(ErrorCode.ROW_NOT_IN_SCHEMA))
        } else {
            projectRepository.updateProjectProgress(project.id, row.id, StitchCount.ZERO)
        }
}
