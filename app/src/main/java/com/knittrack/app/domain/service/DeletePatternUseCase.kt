package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.repository.PatternRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/** Удаляет схему; проекты, которые по ней вязали, остаются без схемы. */
class DeletePatternUseCase @Inject constructor(
    private val patternRepository: PatternRepository,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<PatternId, Unit>(dispatcher) {

    override suspend fun execute(params: PatternId): Result<Unit> = patternRepository.deletePattern(params)
}
