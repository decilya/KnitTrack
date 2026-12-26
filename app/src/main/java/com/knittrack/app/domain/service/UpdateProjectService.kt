package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.model.ProjectDetails
import com.knittrack.app.domain.repository.ProjectRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/**
 * Новые сведения о проекте, как их ввёл человек.
 *
 * @property targetRowCount Цель в рядах; null — без цели.
 */
data class UpdateProjectParams(
    val projectId: ProjectId,
    val name: String,
    val category: Category,
    val targetRowCount: Int?
)

/** Меняет название, категорию и цель проекта. Негодный ввод — [ErrorCode.INVALID_ARGUMENT]. */
class UpdateProjectService @Inject constructor(
    private val projectRepository: ProjectRepository,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<UpdateProjectParams, Unit>(dispatcher) {

    override suspend fun execute(params: UpdateProjectParams): Result<Unit> {
        val name = ProjectName.createOrNull(params.name)
        val target = params.targetRowCount?.let(RowCount::createOrNull)
        val isTargetInvalid = params.targetRowCount != null && target == null
        if (name == null || isTargetInvalid) return Result.Error(AppError.ValidationError(ErrorCode.INVALID_ARGUMENT))
        return projectRepository.updateDetails(params.projectId, ProjectDetails(name, params.category, target))
    }
}
