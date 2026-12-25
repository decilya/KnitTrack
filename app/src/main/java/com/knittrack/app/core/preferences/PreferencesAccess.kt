package com.knittrack.app.core.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import timber.log.Timber
import java.io.IOException

/**
 * Поток настроек, который переживает сбой чтения файла: вместо падения
 * подписчика отдаются пустые настройки, то есть значения по умолчанию.
 */
internal val DataStore<Preferences>.safeData: Flow<Preferences>
    get() = data.catch { error ->
        if (error !is IOException) throw error
        Timber.e(error, "Не удалось прочитать настройки")
        emit(emptyPreferences())
    }

/**
 * Атомарно меняет настройки и переводит сбой записи в [Result.Error].
 *
 * @param operation Имя операции для лога.
 * @param change Изменение, применяемое целиком или не применяемое вовсе.
 */
internal suspend fun DataStore<Preferences>.editSafely(
    operation: String,
    change: (MutablePreferences) -> Unit
): Result<Unit> = try {
    edit { change(it) }
    Result.Success(Unit)
} catch (e: CancellationException) {
    throw e
} catch (e: IOException) {
    Timber.e(e, "%s: сбой записи настроек", operation)
    Result.Error(AppError.IoError(e))
} catch (e: Exception) {
    Timber.e(e, "%s: неожиданная ошибка", operation)
    Result.Error(AppError.UnknownError(e))
}
