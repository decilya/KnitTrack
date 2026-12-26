package com.knittrack.app.presentation.common

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import java.io.Closeable
import java.io.IOException
import timber.log.Timber

/**
 * Отдаёт поток файла операции и закрывает его, когда она закончилась.
 *
 * Владеет потоком ViewModel, а не экран: поворот не должен обрывать запись. Сбой закрытия —
 * тоже ошибка, конец файла мог не записаться.
 */
internal suspend fun <S : Closeable> S.consume(operation: suspend (S) -> Result<Unit>): Result<Unit> = try {
    use { operation(it) }
} catch (e: IOException) {
    Timber.e(e, "Не удалось закрыть файл")
    Result.Error(AppError.IoError(e))
}
