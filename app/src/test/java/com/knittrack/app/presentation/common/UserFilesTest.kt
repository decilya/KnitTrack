package com.knittrack.app.presentation.common

import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Файл пользователя записывается целиком, а о сбое всегда известно. */
@OptIn(ExperimentalCoroutinesApi::class)
class UserFilesTest {

    private val files = UserFiles(UnconfinedTestDispatcher())
    private val events = mutableListOf<String>()
    private val stream = object : ByteArrayOutputStream() {
        override fun close() {
            events += "закрыт"
        }
    }

    /** Экран закрыли посреди записи: она доходит до конца, и только потом файл закрывается. */
    @Test
    fun leavingScreenDoesNotCutTheFile() = runTest(UnconfinedTestDispatcher()) {
        val gate = CompletableDeferred<Unit>()
        val screen = launch {
            files.use({ stream }) {
                gate.await()
                events += "записан"
                Result.Success(Unit)
            }
        }

        launch { screen.cancelAndJoin() }
        gate.complete(Unit)

        assertEquals(listOf("записан", "закрыт"), events)
    }

    /** Файл не открылся, доступ закрыт, конец файла не записался — всё это ошибка, а не падение. */
    @Test
    fun fileFailureIsReported() = runTest {
        val unclosable = object : ByteArrayOutputStream() {
            override fun close() = throw IOException("диск заполнен")
        }
        val openings = listOf<() -> OutputStream?>(
            { null }, { throw IOException("нет файла") }, { throw SecurityException("нет доступа") }, { unclosable }
        )

        val codes = openings.map { open -> (files.use(open) { Result.Success(Unit) } as Result.Error).error.code }

        assertEquals(List(openings.size) { ErrorCode.IO_ERROR }, codes)
    }
}
