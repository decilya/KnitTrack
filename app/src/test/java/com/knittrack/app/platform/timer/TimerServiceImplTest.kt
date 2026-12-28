package com.knittrack.app.platform.timer

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.FakeTimerSnapshotRepository
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.domain.model.ClockReading
import com.knittrack.app.domain.model.TimerSnapshot
import com.knittrack.app.domain.service.TimerState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import kotlin.concurrent.thread
import timber.log.Timber

/**
 * Юнит-тесты для [TimerServiceImpl].
 *
 * Особенность работы с бесконечным таймером:
 *
 * [TimerServiceImpl.start] запускает корутину вида
 * while (isActive) { ...; delay(1000L) } — бесконечный цикл,
 * который никогда не завершается сам по себе.
 *
 * Это создаёт две проблемы в тестах:
 *
 * 1. Нельзя использовать advanceUntilIdle(): он выполняет задачи
 *    в scheduler'е, пока они есть. После каждого тика таймер снова
 *    планирует delay(1000L), поэтому advanceUntilIdle() крутит
 *    виртуальное время бесконечно и не возвращается.
 *
 * 2. Нельзя оставлять job активным в конце теста: runTest дожидается
 *    завершения всех корутин в scheduler'е, а бесконечный цикл не
 *    завершится никогда.
 *
 * Решение — использовать advanceTimeBy(1000L) (выполняет задачи только в текущей
 * виртуальной точке) и обязательно вызывать [TimerServiceImpl.reset]
 * в finally, чтобы отменить job до выхода из runTest.
 *
 * Зачем FakeTimeProvider:
 *
 * Прямое использование System.currentTimeMillis() и
 * SystemClock.elapsedRealtime() делает тесты недетерминированными:
 * нельзя эмулировать NTP-сдвиг, перевод часов или смену часового
 * пояса. [FakeTimeProvider] позволяет управлять обоими часами вручную.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TimerServiceImplTest {

    private companion object {
        /** 2001-09-09, чтобы начало сессии отличалось от нуля. */
        const val INITIAL_WALL_MILLIS = 1_000_000_000_000L

        /** Столько тик ждёт сброса; под замком сброс за это время не пройдёт. */
        const val RESET_WAIT_MILLIS = 200L
    }

    private lateinit var timerManager: TimerServiceImpl
    private lateinit var fakeTime: FakeTimeProvider
    private lateinit var snapshots: FakeTimerSnapshotRepository
    private val testDispatcher = StandardTestDispatcher()

    /** Готовит сервис таймера и фальшивое время. */
    @Before
    fun setUp() {
        fakeTime = FakeTimeProvider(wallClock = INITIAL_WALL_MILLIS)
        snapshots = FakeTimerSnapshotRepository()
        timerManager = TimerServiceImpl(testDispatcher, fakeTime, snapshots)
    }

    /**
     * Обёртка вокруг [runTest] с гарантированной отменой таймера.
     *
     * Без finally { timerManager.reset() } бесконечный job таймера
     * останется в scheduler'е после завершения тела теста, и runTest
     * будет ждать его вечно, пока не сработает таймаут.
     */
    private fun runTimerTest(body: suspend TestScope.() -> Unit) =
        runTest(testDispatcher) {
            try {
                body()
            } finally {
                timerManager.reset()
            }
        }

    /** Сброс из другого потока посреди тика: время сброшенной сессии не возвращается на счётчик. */
    @Test
    fun lateTickDoesNotReviveResetSession() = runTimerTest {
        timerManager.start()
        advanceTimeBy(1L)
        fakeTime.monotonic += 5_000L
        val resetting = thread(start = false) { timerManager.reset() }
        fakeTime.onRead = {
            fakeTime.onRead = {}
            resetting.start()
            resetting.join(RESET_WAIT_MILLIS)
        }

        advanceTimeBy(1_000L)
        resetting.join()

        assertEquals(0L, timerManager.elapsedTime.value)
    }

    // Старт

    /**
     * При первом start() sessionStartTime берётся из wall clock.
     * Это значение уйдёт в Session.startTimestamp при сохранении.
     */
    @Test
    fun startSetsSessionStartTimeFromWallClockAndSwitchesStateToRUNNING() =
        runTimerTest {
            timerManager.start()

            assertEquals(
                INITIAL_WALL_MILLIS,
                timerManager.sessionStartTime.value
            )
            assertEquals(TimerState.RUNNING, timerManager.state.value)
        }

    /**
     * Повторный start() после pause() не должен менять sessionStartTime.
     * Это момент первой сессии, он остаётся в БД неизменным,
     * чтобы статистика не сбивалась.
     */
    @Test
    fun resumeAfterPauseDoesNotChangeSessionStartTime() = runTimerTest {
        timerManager.start()
        val firstStartTime = timerManager.sessionStartTime.value

        timerManager.pause()

        // Прошло 60 секунд реального времени (и wall, и monotonic)
        fakeTime.wallClock += 60_000L
        fakeTime.monotonic += 60_000L

        timerManager.start()
        val secondStartTime = timerManager.sessionStartTime.value

        assertEquals(firstStartTime, secondStartTime)
    }

    // Расчёт elapsedTime

    /**
     * После 5 секунд monotonic-времени elapsedTime = 5.
     *
     * advanceTimeBy(1000L) выполняет только задачи в текущей виртуальной точке —
     * один тик таймера, который читает актуальное
     * [FakeTimeProvider.monotonic] и обновляет _elapsedTime.
     * В отличие от advanceUntilIdle(), возвращается сразу, не крутя
     * виртуальное время.
     */
    @Test
    fun elapsedTimeReflectsMonotonicTimeAfterTick() = runTimerTest {
        timerManager.start()

        // Прокручиваем мок-часы на 5 секунд
        fakeTime.monotonic += 5_000L
        // Выполняем один тик — корутина читает новое время
        advanceTimeBy(1000L)

        assertEquals(5L, timerManager.elapsedTime.value)
    }

    /**
     * NTP-сценарий: wall clock идёт назад на 10 минут (синхронизация
     * после сбоя часов), но monotonic-время продолжает идти вперёд.
     * elapsedTime должен расти, а не падать.
     *
     * Это ключевая проверка того, что System.currentTimeMillis()
     * в таймере не используется — иначе тест упал бы.
     */
    @Test
    fun nTPShiftBackwardsDoesNotAffectElapsedTime() = runTimerTest {
        timerManager.start()

        // 5 секунд monotonic — elapsedTime = 5
        fakeTime.monotonic += 5_000L
        advanceTimeBy(1000L)
        assertEquals(5L, timerManager.elapsedTime.value)

        // NTP-синхронизация: wall clock прыгает назад на 10 минут
        fakeTime.wallClock -= 600_000L

        // Monotonic двигаем ещё на 5 секунд
        fakeTime.monotonic += 5_000L
        advanceTimeBy(1000L)

        // elapsedTime вырос до 10, несмотря на сдвиг wall clock
        assertEquals(10L, timerManager.elapsedTime.value)

        // sessionStartTime — по-прежнему начальное значение
        assertEquals(
            INITIAL_WALL_MILLIS,
            timerManager.sessionStartTime.value
        )
    }

    // Пауза

    /**
     * pause() останавливает корутину, но не сбрасывает elapsedTime.
     * Пользователь может нажать «Пауза», выпить чаю, нажать «Старт» —
     * и время продолжит накапливаться с того же места.
     */
    @Test
    fun pausePreservesElapsedTimeAndSwitchesStateToPAUSED() =
        runTimerTest {
            timerManager.start()

            fakeTime.monotonic += 5_000L
            advanceTimeBy(1000L)
            val elapsedBeforePause = timerManager.elapsedTime.value

            timerManager.pause()

            assertEquals(TimerState.PAUSED, timerManager.state.value)
            assertEquals(elapsedBeforePause, timerManager.elapsedTime.value)
        }

    /**
     * После pause() дальнейший рост monotonic-времени не влияет
     * на elapsedTime: корутина отменена, тики не выполняются.
     */
    @Test
    fun elapsedTimeDoesNotGrowDuringPause() = runTimerTest {
        timerManager.start()

        fakeTime.monotonic += 5_000L
        advanceTimeBy(1000L)
        val beforePause = timerManager.elapsedTime.value

        timerManager.pause()

        // Прошло 30 секунд, но таймер на паузе
        fakeTime.monotonic += 30_000L
        advanceTimeBy(1000L)

        assertEquals(beforePause, timerManager.elapsedTime.value)
    }

    /**
     * После resume (start после pause) elapsedTime продолжает расти,
     * исключая время паузы.
     *
     * Сценарий:
     * - 5 секунд работы (elapsedTime = 5)
     * - pause на 30 секунд
     * - resume, ещё 3 секунды работы
     * - итог: elapsedTime = 8, а не 38
     */
    @Test
    fun elapsedTimeExcludesPausedDurationOnResume() = runTimerTest {
        timerManager.start()
        fakeTime.monotonic += 5_000L
        advanceTimeBy(1000L)

        timerManager.pause()

        // На паузе прошло 30 секунд (и wall, и monotonic двигаются)
        fakeTime.wallClock += 30_000L
        fakeTime.monotonic += 30_000L

        timerManager.start()

        // Ещё 3 секунды работы
        fakeTime.monotonic += 3_000L
        advanceTimeBy(1000L)

        // Ожидаем 8, а не 38 — 30 секунд паузы не считаются
        assertEquals(8L, timerManager.elapsedTime.value)
    }

    // Reset

    /**
     * reset() возвращает всё в исходное состояние: ни sessionStartTime,
     * ни elapsedTime, ни накопленные паузы не сохраняются.
     */
    @Test
    fun resetClearsAllState() = runTimerTest {
        timerManager.start()
        fakeTime.monotonic += 10_000L
        advanceTimeBy(1000L)
        timerManager.pause()

        timerManager.reset()

        assertEquals(0L, timerManager.sessionStartTime.value)
        assertEquals(0L, timerManager.elapsedTime.value)
        assertEquals(TimerState.IDLE, timerManager.state.value)
    }

    // Идемпотентность pause()

    /**
     * pause() в состоянии IDLE должен быть no-op.
     *
     * Без guard pause() из IDLE записывал бы TimerState.PAUSED поверх
     * остановленного таймера — UI показывал бы «пауза» на пустой сессии.
     */
    @Test
    fun pauseInIDLEDoesNotChangeState() = runTimerTest {
        assertEquals(TimerState.IDLE, timerManager.state.value)

        timerManager.pause()

        assertEquals(TimerState.IDLE, timerManager.state.value)
    }

    /** Повторная пауза ничего не меняет: 5 секунд до неё и 3 после дают 8. */
    @Test
    fun repeatedPauseChangesNothing() = runTimerTest {
        timerManager.start()
        fakeTime.monotonic += 5_000L
        advanceTimeBy(1000L)

        timerManager.pause()

        // Пауза ещё 10 секунд, повторный pause() должен игнорироваться
        fakeTime.monotonic += 5_000L
        timerManager.pause()
        fakeTime.monotonic += 5_000L

        timerManager.start()

        // 3 секунды работы после resume
        fakeTime.monotonic += 3_000L
        advanceTimeBy(1000L)

        assertEquals(8L, timerManager.elapsedTime.value)
    }

    // Персистентность (P2 таймер-персистентность)

    /** Новый экземпляр сервиса поверх сохранённого [saved] — так выглядит запуск после смерти процесса. */
    private fun restoreTest(saved: TimerSnapshot, check: suspend TestScope.(TimerServiceImpl) -> Unit) =
        runTimerTest {
            snapshots.snapshot = saved
            val restored = TimerServiceImpl(testDispatcher, fakeTime, snapshots)
            try {
                advanceTimeBy(1L)
                check(restored)
            } finally {
                restored.reset()
            }
        }

    private fun running(elapsedMillis: Long) = TimerSnapshot(
        TimerState.RUNNING, INITIAL_WALL_MILLIS, elapsedMillis, ClockReading(0L, INITIAL_WALL_MILLIS, bootCount = 1)
    )

    /** После смерти процесса таймер идёт дальше и учитывает время, пока приложения не было. */
    @Test
    fun runningTimerContinuesAfterProcessDeath() {
        fakeTime.monotonic = 10_000L
        restoreTest(running(elapsedMillis = 5_000L)) { restored ->
            assertEquals(TimerState.RUNNING, restored.state.value)
            assertEquals(15L, restored.elapsedTime.value)
            fakeTime.monotonic += 2_000L
            advanceTimeBy(1_000L)
            assertEquals(17L, restored.elapsedTime.value)
        }
    }

    /** После перезагрузки таймер стоит на паузе со всем временем, и это сразу сохранено. */
    @Test
    fun rebootedTimerIsPausedAndSaved() {
        fakeTime.bootCount = 2
        fakeTime.wallClock += 60_000L
        restoreTest(running(elapsedMillis = 5_000L)) { restored ->
            assertEquals(TimerState.PAUSED, restored.state.value)
            assertEquals(65L, restored.elapsedTime.value)
            assertEquals(INITIAL_WALL_MILLIS, restored.sessionStartTime.value)
            assertEquals(TimerState.PAUSED, snapshots.snapshot?.state)
        }
    }

    /** На ходу время сохраняется раз в минуту: его возьмут, если после перезагрузки часы отстанут. */
    @Test
    fun runningTimerIsSavedEveryMinute() = runTimerTest {
        timerManager.start()
        advanceTimeBy(1L)
        fakeTime.monotonic += 60_000L

        advanceTimeBy(59_000L)
        assertEquals(0L, snapshots.snapshot?.elapsedMillis)
        advanceTimeBy(1_000L)
        assertEquals(60_000L, snapshots.snapshot?.elapsedMillis)
    }

    /** Начатая сессия сразу сохранена: процесс могут убить в любой момент. */
    @Test
    fun startSavesSnapshot() = runTimerTest {
        timerManager.start()
        advanceTimeBy(1L)
        val s = snapshots.snapshot
        assertEquals(TimerState.RUNNING, s?.state)
        assertEquals(INITIAL_WALL_MILLIS, s?.sessionStartTime)
    }

    /**
     * Сбой сохранения снимка не глотается молча: [Result.Error] из
     * `save` логируется через `Timber.e`. Состояние таймера
     * при этом не меняется.
     */
    @Test
    fun saveSnapshotFailureIsLoggedAsError() = runTimerTest {
        val errors = mutableListOf<Throwable?>()
        val tree = object : Timber.Tree() {
            override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
                if (priority == android.util.Log.ERROR) errors += t
            }
        }
        Timber.plant(tree)
        try {
            val failure = RuntimeException("disk full")
            snapshots.saveFailure = AppError.IoError(failure)

            timerManager.start()
            advanceTimeBy(1L)

            assertEquals(listOf<Throwable?>(failure), errors)
            assertEquals(TimerState.RUNNING, timerManager.state.value)
        } finally {
            Timber.uproot(tree)
        }
    }

    /** После сброса сохранённой сессии нет: она не вернётся при следующем запуске. */
    @Test
    fun resetClearsSnapshot() = runTimerTest {
        timerManager.start()
        advanceTimeBy(1L)
        assertNotNull(snapshots.snapshot)
        timerManager.reset()
        advanceTimeBy(1L)
        assertNull(snapshots.snapshot)
    }
}
