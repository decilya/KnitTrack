package com.knittrack.app.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import kotlinx.coroutines.CancellationException
import timber.log.Timber

/**
 * Выполняет запрос к базе; сбой записывает в журнал и возвращает как [AppError.DatabaseError].
 *
 * @param operation Название действия для журнала.
 * @param conflict Что означает нарушенное ограничение базы; null — это такой же сбой, как остальные.
 */
internal inline fun <T> databaseCall(
    operation: String,
    conflict: AppError? = null,
    call: () -> Result<T>
): Result<T> = try {
    call()
} catch (e: CancellationException) {
    throw e
} catch (e: SQLiteConstraintException) {
    Timber.w(e, "%s: нарушено ограничение базы", operation)
    Result.Error(conflict ?: AppError.DatabaseError(e))
} catch (e: Exception) {
    Timber.e(e, "%s failed", operation)
    Result.Error(AppError.DatabaseError(e))
}

/** Меняет существующую запись: [change] возвращает число строк, ноль строк — ошибка [notFound]. */
internal inline fun changeExisting(operation: String, notFound: AppError, change: () -> Int): Result<Unit> =
    databaseCall(operation) { if (change() == 0) Result.Error(notFound) else Result.Success(Unit) }
