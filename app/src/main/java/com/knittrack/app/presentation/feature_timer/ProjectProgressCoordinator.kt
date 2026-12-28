package com.knittrack.app.presentation.feature_timer

import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.service.GetAllProjectsService
import com.knittrack.app.domain.service.GetPatternByIdService
import com.knittrack.app.domain.service.MoveChartRowParams
import com.knittrack.app.domain.service.MoveChartRowUseCase
import com.knittrack.app.domain.service.SetProjectRowsParams
import com.knittrack.app.domain.service.SetProjectRowsUseCase
import com.knittrack.app.domain.service.UpdateStitchParams
import com.knittrack.app.domain.service.UpdateStitchUseCase
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Прогресс проекта по схеме для [TimerViewModel]: проекты, схема, ряд и петля.
 * State экрана собирает ViewModel.
 */
class ProjectProgressCoordinator @Inject constructor(
    private val getAllProjects: GetAllProjectsService,
    private val getPattern: GetPatternByIdService,
    private val moveChartRow: MoveChartRowUseCase,
    private val updateStitchUseCase: UpdateStitchUseCase,
    private val setProjectRows: SetProjectRowsUseCase
) {
    private val moves = Mutex()

    /** Поток проектов. */
    fun projects(): Flow<Result<List<Project>>> = getAllProjects(Unit)

    /** Схема со всеми рядами. */
    suspend fun chart(patternId: PatternId): Result<Pattern> = getPattern(patternId)

    /**
     * Сдвигает ряд схемы. Сдвиги идут по очереди: каждый отсчитывается от результата
     * прошлого. Уход с экрана их не отменяет, иначе схема отстала бы от счётчика.
     */
    suspend fun moveChart(params: MoveChartRowParams): Result<Unit> =
        withContext(NonCancellable) { moves.withLock { moveChartRow(params) } }

    /**
     * Ставит число рядов и повтор, схема сдвигается следом; стоит в той же очереди, что и сдвиги.
     * Возвращает, сколько рядов осталось в идущей сессии.
     */
    suspend fun setRows(params: SetProjectRowsParams): Result<RowCount> =
        withContext(NonCancellable) { moves.withLock { setProjectRows(params) } }

    /** Меняет счёт петель в текущем ряду; стоит в той же очереди, что и сдвиги рядов. */
    suspend fun updateStitch(params: UpdateStitchParams): Result<Unit> =
        withContext(NonCancellable) { moves.withLock { updateStitchUseCase(params) } }
}
