package com.knittrack.app.core.base

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import timber.log.Timber

/** Общая обработка сбоев: на неё полагаются все сценарии с одним результатом и с потоком. */
@OptIn(ExperimentalCoroutinesApi::class)
class BaseUseCaseTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val failure = IllegalStateException("сбой")
    private val logged = mutableListOf<Throwable?>()
    private val log = object : Timber.Tree() {
        override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
            logged += t
        }
    }

    private fun single(block: () -> Int) = object : BaseUseCase<Unit, Int>(dispatcher) {
        override suspend fun execute(params: Unit): Result<Int> = Result.Success(block())
    }

    private fun stream(cause: Exception) = object : BaseFlowUseCase<Unit, Int>(dispatcher) {
        override fun execute(params: Unit): Flow<Int> = flow {
            emit(1)
            throw cause
        }
    }

    /** Подключает лог, который запоминает исключения. */
    @Before
    fun plantLog() = Timber.plant(log)

    /** Отключает лог, чтобы он не достался другим тестам. */
    @After
    fun uprootLog() = Timber.uproot(log)

    /** Непредвиденное исключение становится ошибкой и остаётся в логе. */
    @Test
    fun unexpectedFailureIsLoggedAndReturned() = runTest(dispatcher) {
        assertEquals(Result.Error(AppError.UnknownError(failure)), single { throw failure }(Unit))
        assertEquals(listOf<Throwable?>(failure), logged)
    }

    /** Сбой потока приходит последним элементом: полученное до него не теряется. */
    @Test
    fun streamFailureIsLoggedAndEmittedLast() = runTest(dispatcher) {
        assertEquals(
            listOf(Result.Success(1), Result.Error(AppError.UnknownError(failure))),
            stream(failure)(Unit).toList()
        )
        assertEquals(listOf<Throwable?>(failure), logged)
    }

    /** Отмена корутины — не сбой: её нельзя превращать в ошибку. */
    @Test
    fun cancellationIsNotSwallowed() {
        val cancellation = CancellationException("отмена")

        assertThrows("один результат", CancellationException::class.java) {
            runTest(dispatcher) { single { throw cancellation }(Unit) }
        }
        assertThrows("поток", CancellationException::class.java) {
            runTest(dispatcher) { stream(cancellation)(Unit).toList() }
        }
        assertEquals(emptyList<Throwable?>(), logged)
    }
}
