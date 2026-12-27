package com.knittrack.app.core.base

import com.knittrack.app.core.common.AppErrorMapper
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Сценарий с одним результатом: выполняется на фоновом диспетчере, а непредвиденное
 * исключение пишет в лог и возвращает как [Result.Error].
 *
 * @see BaseFlowUseCase Сценарий, который возвращает поток.
 */
abstract class BaseUseCase<in Params, out T>(
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) {
    /** Сам сценарий. Ожидаемый отказ возвращается как [Result.Error], а не исключением. */
    protected abstract suspend fun execute(params: Params): Result<T>

    /** Запускает сценарий; отмена корутины проходит насквозь. */
    suspend operator fun invoke(params: Params): Result<T> = withContext(dispatcher) {
        try {
            execute(params)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Unexpected failure in %s", this@BaseUseCase.javaClass.simpleName)
            Result.Error(AppErrorMapper.map(e))
        }
    }
}
