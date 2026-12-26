package com.knittrack.app.platform.timer

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.FakeSettingsRepository
import com.knittrack.app.core.common.TimeProvider
import com.knittrack.app.domain.model.TimerSnapshot
import com.knittrack.app.domain.service.TimerState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.ZoneId
import java.time.ZoneOffset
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

    private lateinit var timerManager: TimerServiceImpl
    private lateinit var fakeTime: FakeTimeProvider
    private lateinit var fakeRepo: FakeSettingsRepository
    private val testDispatcher = StandardTestDispatcher()

    /** Готовит сервис таймера и фальшивое время. */
    @Before
    fun setUp() {
        fakeTime = FakeTimeProvider()
        fakeRepo = FakeSettingsRepository()
        timerManager = TimerServiceImpl(testDispatcher, fakeTime, fakeRepo)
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
                FakeTimeProvider.INITIAL_WALL_MILLIS,
                timerManager.sessionStartTime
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
        val firstStartTime = timerManager.sessionStartTime

        timerManager.pause()

        // Прошло 60 секунд реального времени (и wall, и monotonic)
        fakeTime.wallMillis += 60_000L
        fakeTime.elapsedMillis += 60_000L

        timerManager.start()
        val secondStartTime = timerManager.sessionStartTime

        assertEquals(firstStartTime, secondStartTime)
    }

    // Расчёт elapsedTime

    /**
     * После 5 секунд monotonic-времени elapsedTime = 5.
     *
     * advanceTimeBy(1000L) выполняет только задачи в текущей виртуальной точке —
     * один тик таймера, который читает актуальное
     * [FakeTimeProvider.elapsedMillis] и обновляет _elapsedTime.
     * В отличие от advanceUntilIdle(), возвращается сразу, не крутя
     * виртуальное время.
     */
    @Test
    fun elapsedTimeReflectsMonotonicTimeAfterTick() = runTimerTest {
        timerManager.start()

        // Прокручиваем мок-часы на 5 секунд
        fakeTime.elapsedMillis += 5_000L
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
        fakeTime.elapsedMillis += 5_000L
        advanceTimeBy(1000L)
        assertEquals(5L, timerManager.elapsedTime.value)

        // NTP-синхронизация: wall clock прыгает назад на 10 минут
        fakeTime.wallMillis -= 600_000L

        // Monotonic двигаем ещё на 5 секунд
        fakeTime.elapsedMillis += 5_000L
        advanceTimeBy(1000L)

        // elapsedTime вырос до 10, несмотря на сдвиг wall clock
        assertEquals(10L, timerManager.elapsedTime.value)

        // sessionStartTime — по-прежнему начальное значение
        assertEquals(
            FakeTimeProvider.INITIAL_WALL_MILLIS,
            timerManager.sessionStartTime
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

            fakeTime.elapsedMillis += 5_000L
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

        fakeTime.elapsedMillis += 5_000L
        advanceTimeBy(1000L)
        val beforePause = timerManager.elapsedTime.value

        timerManager.pause()

        // Прошло 30 секунд, но таймер на паузе
        fakeTime.elapsedMillis += 30_000L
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
        fakeTime.elapsedMillis += 5_000L
        advanceTimeBy(1000L)

        timerManager.pause()

        // На паузе прошло 30 секунд (и wall, и monotonic двигаются)
        fakeTime.wallMillis += 30_000L
        fakeTime.elapsedMillis += 30_000L

        timerManager.start()

        // Ещё 3 секунды работы
        fakeTime.elapsedMillis += 3_000L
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
        fakeTime.elapsedMillis += 10_000L
        advanceTimeBy(1000L)
        timerManager.pause()

        timerManager.reset()

        assertEquals(0L, timerManager.sessionStartTime)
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

    /**
     * Повторный pause() не должен перезаписывать lastPauseElapsed.
     *
     * Сценарий:
     * - start, 5 сек работы
     * - pause (lastPauseElapsed = 5s)
     * - 10 сек на паузе, пользователь случайно жмёт pause() ещё раз
     * - resume, 3 сек работы
     *
     * С guard (lastPauseElapsed остаётся 5s):
     *   totalPausedDuration += 15s - 5s = 10s
     *   elapsedTime = (15s + 3s - 10s) / 1000 = 8
     *
     * Без guard (lastPauseElapsed перезаписался на 10s):
     *   totalPausedDuration += 15s - 10s = 5s
     *   elapsedTime = (15s + 3s - 5s) / 1000 = 13 — скачок вперёд.
     */
    @Test
    fun repeatedPauseDoesNotResetLastPauseElapsed() = runTimerTest {
        timerManager.start()
        fakeTime.elapsedMillis += 5_000L
        advanceTimeBy(1000L)

        timerManager.pause()

        // Пауза ещё 10 секунд, повторный pause() должен игнорироваться
        fakeTime.elapsedMillis += 5_000L
        timerManager.pause()
        fakeTime.elapsedMillis += 5_000L

        timerManager.start()

        // 3 секунды работы после resume
        fakeTime.elapsedMillis += 3_000L
        advanceTimeBy(1000L)

        assertEquals(8L, timerManager.elapsedTime.value)
    }

    // Персистентность (P2 таймер-персистентность)

    /**
     * Восстановление из snapshot с state=RUNNING: state и elapsedTime
     * пересчитаны от sessionStartElapsed, тикер запущен.
     */
    @Test
    fun restoreFromSnapshotRunningRestoresStateAndElapsed() = runTest(testDispatcher) {
        val localRepo = FakeSettingsRepository()
        localRepo.setSnapshot(
            TimerSnapshot(
                state = TimerState.RUNNING,
                sessionStartTime = 1_000L,
                sessionStartElapsed = 100_000L,
                totalPausedDuration = 0L,
                lastPauseElapsed = 0L
            )
        )
        fakeTime.elapsedMillis = 110_000L
        val manager = TimerServiceImpl(testDispatcher, fakeTime, localRepo)
        try {
            advanceTimeBy(1L)
            assertEquals(TimerState.RUNNING, manager.state.value)
            assertEquals(10L, manager.elapsedTime.value)
        } finally {
            manager.reset()
        }
    }

    /**
     * Восстановление из snapshot с state=PAUSED: state = PAUSED,
     * elapsedTime фиксирован на момент паузы (lastPauseElapsed).
     */
    @Test
    fun restoreFromSnapshotPausedRestoresState() = runTest(testDispatcher) {
        val localRepo = FakeSettingsRepository()
        localRepo.setSnapshot(
            TimerSnapshot(
                state = TimerState.PAUSED,
                sessionStartTime = 1_000L,
                sessionStartElapsed = 100_000L,
                totalPausedDuration = 0L,
                lastPauseElapsed = 105_000L
            )
        )
        fakeTime.elapsedMillis = 200_000L
        val manager = TimerServiceImpl(testDispatcher, fakeTime, localRepo)
        try {
            advanceTimeBy(1L)
            assertEquals(TimerState.PAUSED, manager.state.value)
            assertEquals(5L, manager.elapsedTime.value)
        } finally {
            manager.reset()
        }
    }

    /**
     * Reboot: elapsedRealtime сброшен, snapshot.sessionStartElapsed >
     * nowElapsed → clear и IDLE.
     */
    @Test
    fun restoreFromSnapshotRebootClearsAndStaysIdle() = runTest(testDispatcher) {
        val localRepo = FakeSettingsRepository()
        localRepo.setSnapshot(
            TimerSnapshot(
                state = TimerState.RUNNING,
                sessionStartTime = 1_000L,
                sessionStartElapsed = 200_000L,
                totalPausedDuration = 0L,
                lastPauseElapsed = 0L
            )
        )
        fakeTime.elapsedMillis = 100_000L
        val manager = TimerServiceImpl(testDispatcher, fakeTime, localRepo)
        try {
            advanceTimeBy(1L)
            assertEquals(TimerState.IDLE, manager.state.value)
            assertEquals(0L, manager.elapsedTime.value)
            assertNull(localRepo.snapshot)
        } finally {
            manager.reset()
        }
    }

    /**
     * Reboot в состоянии PAUSED: `sessionStartElapsed > nowElapsed` делает
     * снимок невалидным независимо от state → clear и IDLE.
     */
    @Test
    fun restoreFromSnapshotPausedRebootClearsAndStaysIdle() = runTest(testDispatcher) {
        val localRepo = FakeSettingsRepository()
        localRepo.setSnapshot(
            TimerSnapshot(
                state = TimerState.PAUSED,
                sessionStartTime = 1_000L,
                sessionStartElapsed = 200_000L,
                totalPausedDuration = 0L,
                lastPauseElapsed = 250_000L
            )
        )
        fakeTime.elapsedMillis = 100_000L
        val manager = TimerServiceImpl(testDispatcher, fakeTime, localRepo)
        try {
            advanceTimeBy(1L)
            assertEquals(TimerState.IDLE, manager.state.value)
            assertEquals(0L, manager.elapsedTime.value)
            assertNull(localRepo.snapshot)
        } finally {
            manager.reset()
        }
    }

    /**
     * После перезагрузки устройство проработало дольше, чем до старта сессии:
     * старт похож на прошлое, но пауза осталась в будущем — снимок невалиден.
     */
    @Test
    fun restoreWithPauseInFutureClearsAndStaysIdle() = runTest(testDispatcher) {
        val localRepo = FakeSettingsRepository()
        localRepo.setSnapshot(
            TimerSnapshot(
                state = TimerState.PAUSED,
                sessionStartTime = 1_000L,
                sessionStartElapsed = 50_000L,
                totalPausedDuration = 0L,
                lastPauseElapsed = 250_000L
            )
        )
        fakeTime.elapsedMillis = 100_000L
        val manager = TimerServiceImpl(testDispatcher, fakeTime, localRepo)
        try {
            advanceTimeBy(1L)
            assertEquals(TimerState.IDLE, manager.state.value)
            assertNull(localRepo.snapshot)
        } finally {
            manager.reset()
        }
    }

    /** start() сохраняет snapshot в SettingsRepository (async). */
    @Test
    fun startSavesSnapshot() = runTimerTest {
        timerManager.start()
        advanceTimeBy(1L)
        val s = fakeRepo.snapshot
        assertEquals(TimerState.RUNNING, s?.state)
        assertEquals(FakeTimeProvider.INITIAL_WALL_MILLIS, s?.sessionStartTime)
    }

    /**
     * Сбой сохранения снимка не глотается молча: [Result.Error] из
     * `saveTimerSnapshot` логируется через `Timber.e`. Состояние таймера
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
            fakeRepo.saveFailure = AppError.IoError(failure)

            timerManager.start()
            advanceTimeBy(1L)

            assertEquals(listOf<Throwable?>(failure), errors)
            assertEquals(TimerState.RUNNING, timerManager.state.value)
        } finally {
            Timber.uproot(tree)
        }
    }

    /** reset() очищает snapshot (async). */
    @Test
    fun resetClearsSnapshot() = runTimerTest {
        timerManager.start()
        advanceTimeBy(1L)
        fakeRepo.setSnapshot(
            TimerSnapshot(TimerState.RUNNING, 1L, 0L, 0L, 0L)
        )
        timerManager.reset()
        advanceTimeBy(1L)
        assertNull(fakeRepo.snapshot)
    }
}

/**
 * Управляемый провайдер времени для тестов.
 *
 * Зачем два независимых поля:
 *
 * [TimerServiceImpl] использует два разных типа времени:
 * - [wallMillis] — аналог System.currentTimeMillis() для sessionStartTime.
 * - [elapsedMillis] — аналог SystemClock.elapsedRealtime() для elapsedTime.
 *
 * Тесты могут двигать их независимо: например, эмулировать NTP-сдвиг
 * (wall назад, monotonic вперёд) — так проверяется устойчивость
 * к переводу часов.
 *
 * Значения по умолчанию:
 *
 * [INITIAL_WALL_MILLIS] — произвольное реалистичное значение (близко
 * к 2001 году), чтобы отличать «до старта» от «после старта».
 * elapsedMillis стартует с 0 — момент загрузки устройства
 * в тестовой симуляции.
 */
private class FakeTimeProvider : TimeProvider {

    /** Мок wall clock (Unix epoch). Управляется тестом. */
    var wallMillis: Long = INITIAL_WALL_MILLIS

    /** Мок monotonic-времени (с момента загрузки). Управляется тестом. */
    var elapsedMillis: Long = 0L

    override fun currentTimeMillis(): Long = wallMillis

    override fun elapsedRealtime(): Long = elapsedMillis

    override fun zone(): ZoneId = ZoneOffset.UTC

    companion object {
        /** 2001-09-09T01:46:40Z — просто для отличия от 0. */
        const val INITIAL_WALL_MILLIS = 1_000_000_000_000L
    }
}
