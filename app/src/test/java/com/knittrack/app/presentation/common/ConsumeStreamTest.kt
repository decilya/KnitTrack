package com.knittrack.app.presentation.common

import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Жизнь потока файла, выбранного пользователем. */
class ConsumeStreamTest {

    private var isClosed = false
    private val stream = object : ByteArrayOutputStream() {
        override fun close() {
            isClosed = true
        }
    }

    /** Поток открыт, пока идёт запись, и закрыт после неё. */
    @Test
    fun streamIsClosedAfterOperation() = runTest {
        val outcome = stream.consume {
            delay(1_000)
            assertFalse(isClosed)
            Result.Success(Unit)
        }

        assertEquals(Result.Success(Unit), outcome)
        assertTrue(isClosed)
    }

    /** Сбой закрытия — ошибка: конец файла мог не записаться. */
    @Test
    fun closeFailureIsReported() = runTest {
        val failing = object : ByteArrayOutputStream() {
            override fun close() = throw IOException("диск заполнен")
        }

        val outcome = failing.consume { Result.Success(Unit) }

        assertEquals(ErrorCode.IO_ERROR, (outcome as Result.Error).error.code)
    }
}
