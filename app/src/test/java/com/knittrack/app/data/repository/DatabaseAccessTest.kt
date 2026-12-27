package com.knittrack.app.data.repository

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Правила [databaseCall] и [changeExisting]; нарушенные ограничения проверяют тесты на настоящей базе. */
class DatabaseAccessTest {

    private val missing = AppError.NotFoundError(ErrorCode.PROJECT_NOT_FOUND)

    /** Сбой базы становится ошибкой, а не исключением. */
    @Test
    fun failureBecomesError() {
        val failure = IllegalStateException("db")

        assertEquals(Result.Error(AppError.DatabaseError(failure)), databaseCall<Unit>("read") { throw failure })
    }

    /** Отмена корутины — не сбой базы, её глотать нельзя. */
    @Test
    fun cancellationIsRethrown() {
        assertThrows(CancellationException::class.java) {
            databaseCall<Unit>("read") { throw CancellationException("stop") }
        }
    }

    /** Ни одной изменённой строки — записи нет. */
    @Test
    fun nothingChangedMeansNotFound() {
        assertEquals(Result.Error(missing), changeExisting("delete", missing) { 0 })
        assertEquals(Result.Success(Unit), changeExisting("delete", missing) { 1 })
    }
}
