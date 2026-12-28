package com.knittrack.app.domain.service

import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.PatternUuid
import com.knittrack.app.core.common.ErrorCode

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.repository.PatternRepository
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject

/**
 * Создаёт схему без рядов в Domain. Ряды пишет репозиторий: у них ещё нет id.
 */
class CreatePatternUseCase @Inject constructor(
    private val patternRepository: PatternRepository,
    private val uuids: UuidGenerator,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<CreatePatternParams, PatternId>(dispatcher) {

    override suspend fun execute(params: CreatePatternParams): Result<PatternId> {
        if (params.rowCount.value !in 1..PatternContent.MAX_ROWS) {
            return Result.Error(AppError.ValidationError(ErrorCode.INVALID_ROW_COUNT))
        }
        val pattern = Pattern(
            id = PatternId.ZERO,
            name = params.name,
            reading = PatternReading(
                technique = params.technique,
                direction = params.direction,
                isReversible = false
            ),
            uuid = PatternUuid.create(uuids.next())
        )
        return patternRepository.addPattern(pattern, params.rowCount)
    }
}
