package com.knittrack.app.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Комбинаторы [Result]. */
class ResultTest {

    private val success: Result<Int> = Result.Success(5)
    private val failure: Result<Int> = Result.Error(AppError.ValidationError(ErrorCode.INVALID_ARGUMENT))

    /** Преобразования меняют успех, а ошибку передают дальше. */
    @Test
    fun transformationsKeepError() {
        assertEquals(Result.Success(10), success.map { it * 2 })
        assertEquals(failure, failure.map { it * 2 })
        assertEquals(Result.Success(6), success.flatMap { Result.Success(it + 1) })
        assertEquals(failure, success.flatMap { failure })
        assertEquals(failure, failure.flatMap { Result.Success(it + 1) })
    }

    /** Срабатывает обработчик только своего исхода. */
    @Test
    fun callbacksMatchOutcome() {
        val calls = mutableListOf<String>()

        success.onSuccess { calls += "успех $it" }.onError { calls += "лишний вызов" }
        failure.onSuccess { calls += "лишний вызов" }.onError { calls += it.code.name }

        assertEquals(listOf("успех 5", "INVALID_ARGUMENT"), calls)
    }

    /** Ошибка превращается в null. */
    @Test
    fun getOrNullHidesError() {
        assertEquals(5, success.getOrNull())
        assertNull(failure.getOrNull())
    }
}
