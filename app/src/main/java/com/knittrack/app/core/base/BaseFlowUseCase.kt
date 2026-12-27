package com.knittrack.app.core.base

import com.knittrack.app.core.common.AppErrorMapper
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import timber.log.Timber

/**
 * Сценарий, который возвращает поток: работает на фоновом диспетчере, а сбой источника
 * пишет в лог и отдаёт последним элементом как [Result.Error].
 *
 * @see BaseUseCase Сценарий с одним результатом.
 */
abstract class BaseFlowUseCase<in Params, out T>(
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) {
    /** Поток значений без обработки сбоев. */
    protected abstract fun execute(params: Params): Flow<T>

    /** Запускает сценарий; отмена корутины проходит насквозь. */
    operator fun invoke(params: Params): Flow<Result<T>> = execute(params)
        // Тип указан явно: иначе выводится Flow<Result.Success<T>>, и catch не сможет отдать ошибку.
        .map<T, Result<T>> { value -> Result.Success(value) }
        .catch { e ->
            if (e is CancellationException) throw e
            Timber.e(e, "Unexpected failure in %s", this@BaseFlowUseCase.javaClass.simpleName)
            emit(Result.Error(AppErrorMapper.map(e)))
        }
        .flowOn(dispatcher)
}
