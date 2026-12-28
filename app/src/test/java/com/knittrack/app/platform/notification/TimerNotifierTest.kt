package com.knittrack.app.platform.notification

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.knittrack.app.R
import com.knittrack.app.core.common.TimeProvider
import com.knittrack.app.domain.service.TimerService
import com.knittrack.app.domain.service.TimerState
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Уведомление таймера: что видно в шторке в каждом состоянии. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class TimerNotifierTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val manager = context.getSystemService(NotificationManager::class.java)

    private val timerState = MutableStateFlow(TimerState.IDLE)
    private val elapsedSeconds = MutableStateFlow(0L)
    private val restored = MutableStateFlow(true)
    private val sessionStart = MutableStateFlow(0L)
    private var now = NOW

    private val timerService = mockk<TimerService> {
        every { state } returns timerState
        every { elapsedTime } returns elapsedSeconds
        every { isRestored } returns restored
        every { sessionStartTime } returns sessionStart
    }
    private val timeProvider = mockk<TimeProvider> { every { currentTimeMillis() } answers { now } }

    private fun TestScope.follow() {
        val notifier = TimerNotifier(context, timerService, timeProvider)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { notifier.follow() }
    }

    private fun setTimer(state: TimerState, elapsed: Long, start: Long = NOW) {
        elapsedSeconds.value = elapsed
        sessionStart.value = start
        timerState.value = state
    }

    private fun shown(): Notification? = shadowOf(manager).getNotification(TimerNotifier.NOTIFICATION_ID)

    private fun Notification?.title(): String? = this?.extras?.getString(Notification.EXTRA_TITLE)

    /** Секунды идущего таймера считает система, с уже накопленного времени. */
    @Test
    fun runningTimerIsCountedBySystem() = runTest {
        setTimer(TimerState.RUNNING, elapsed = 90L)
        follow()

        val notification = shown()
        assertEquals(context.getString(R.string.timer_running), notification.title())
        assertEquals(NOW - 90_000L, notification?.`when`)
        assertEquals(true, notification?.extras?.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertTrue(notification != null && notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
    }

    /** На паузе время стоит, после продолжения идёт с того же места. */
    @Test
    fun pauseFreezesTimeAndResumeContinuesIt() = runTest {
        setTimer(TimerState.RUNNING, elapsed = 0L)
        follow()

        setTimer(TimerState.PAUSED, elapsed = 3_725L)
        val paused = shown()
        assertEquals(context.getString(R.string.timer_paused), paused.title())
        assertEquals("01:02:05", paused?.extras?.getString(Notification.EXTRA_TEXT))
        assertEquals(false, paused?.extras?.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))

        now += 600_000L
        setTimer(TimerState.RUNNING, elapsed = 3_725L)
        assertEquals(now - 3_725_000L, shown()?.`when`)
    }

    /** Сброс убирает уведомление. */
    @Test
    fun resetRemovesNotification() = runTest {
        setTimer(TimerState.RUNNING, elapsed = 5L)
        follow()

        setTimer(TimerState.IDLE, elapsed = 0L, start = 0L)

        assertNull(shown())
    }

    /** Новая сессия сразу после старой: отсчёт с нуля, хотя таймер всё время «идёт». */
    @Test
    fun nextSessionStartsFromZero() = runTest {
        setTimer(TimerState.RUNNING, elapsed = 90L)
        follow()

        now += 1_000L
        setTimer(TimerState.RUNNING, elapsed = 0L, start = now)

        assertEquals(now, shown()?.`when`)
    }

    /** Смахнутое уведомление не возвращается каждую секунду: за секундами никто и не следит. */
    @Test
    fun dismissedNotificationDoesNotReturnOnTick() = runTest {
        setTimer(TimerState.RUNNING, elapsed = 5L)
        follow()
        manager.cancel(TimerNotifier.NOTIFICATION_ID)

        elapsedSeconds.value = 6L

        assertNull(shown())
        assertEquals(0, elapsedSeconds.subscriptionCount.value)
    }

    /** Пока таймер не восстановлен, уведомление прошлого процесса не трогается. */
    @Test
    fun previousNotificationStaysUntilRestore() = runTest {
        manager.notify(TimerNotifier.NOTIFICATION_ID, Notification())
        restored.value = false
        follow()
        assertNotNull(shown())

        restored.value = true

        assertNull(shown())
    }

    private companion object {
        const val NOW = 1_800_000_000_000L
    }
}
