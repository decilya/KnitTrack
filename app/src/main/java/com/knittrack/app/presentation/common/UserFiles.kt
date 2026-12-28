package com.knittrack.app.presentation.common

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import java.io.Closeable
import java.io.FileNotFoundException
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import timber.log.Timber

/** Работа с файлом, который пользователь выбрал в системном окне. */
class UserFiles @Inject constructor(@param:IoDispatcher private val dispatcher: CoroutineDispatcher) {

    /**
     * Открывает файл, отдаёт его поток операции и закрывает.
     *
     * Уход с экрана работу не прерывает: файл остался бы записан наполовину. Сбой закрытия —
     * тоже ошибка, конец файла мог не записаться.
     *
     * @param open Открывает файл; может ждать сеть или диск. null — файла нет.
     */
    suspend fun <S : Closeable> use(open: () -> S?, operation: suspend (S) -> Result<Unit>): Result<Unit> =
        withContext(NonCancellable + dispatcher) {
            try {
                open()?.use { operation(it) } ?: Result.Error(AppError.IoError(FileNotFoundException()))
            } catch (e: IOException) {
                failure(e)
            } catch (e: SecurityException) {
                failure(e)
            }
        }

    private fun failure(cause: Exception): Result.Error {
        Timber.e(cause, "Сбой работы с файлом")
        return Result.Error(AppError.IoError(cause))
    }
}
