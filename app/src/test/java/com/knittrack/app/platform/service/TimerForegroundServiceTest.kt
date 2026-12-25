package com.knittrack.app.platform.service

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.knittrack.app.R
import com.knittrack.app.domain.service.TimerService
import com.knittrack.app.domain.service.TimerState
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import javax.inject.Inject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Тесты [TimerForegroundService] с настоящим Hilt-графом (Robolectric). */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class TimerForegroundServiceTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var timerService: TimerService

    private val context: Context = ApplicationProvider.getApplicationContext()

    /** Дожидается восстановления таймера и сбрасывает общее состояние между тестами. */
    @Before
    fun setUp() {
        hiltRule.inject()
        waitUntil { timerService.isRestored.value }
        timerService.reset()
    }

    private fun startService(intent: Intent? = Intent(context, TimerForegroundService::class.java)): Pair<TimerForegroundService, Int> {
        val service = Robolectric.buildService(TimerForegroundService::class.java).create().get()
        return service to service.onStartCommand(intent, 0, 1)
    }

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + WAIT_MILLIS
        while (!condition()) {
            shadowOf(Looper.getMainLooper()).idle()
            check(System.currentTimeMillis() < deadline) { "Условие не выполнено за $WAIT_MILLIS мс" }
            Thread.sleep(10)
        }
    }

    private fun latestTitle(): String? {
        val manager = context.getSystemService(NotificationManager::class.java)
        return shadowOf(manager).getNotification(TimerForegroundService.NOTIFICATION_ID)
            ?.extras?.getString(Notification.EXTRA_TITLE)
    }

    /** Сервис уходит в foreground и показывает идущий таймер; режим START_STICKY. */
    @Test
    fun runningTimerIsShownInForeground() {
        timerService.start()

        val (service, result) = startService()

        assertEquals(Service.START_STICKY, result)
        assertEquals(TimerForegroundService.NOTIFICATION_ID, shadowOf(service).lastForegroundNotificationId)
        waitUntil { latestTitle() == context.getString(R.string.timer_running) }
    }

    /** Пауза и продолжение видны в уведомлении. */
    @Test
    fun notificationFollowsPauseAndResume() {
        timerService.start()
        startService()

        timerService.pause()
        waitUntil { latestTitle() == context.getString(R.string.timer_paused) }

        timerService.start()
        waitUntil { latestTitle() == context.getString(R.string.timer_running) }
    }

    /** Сброс таймера останавливает сервис. */
    @Test
    fun resetStopsService() {
        timerService.start()
        val (service, _) = startService()

        timerService.reset()

        waitUntil { shadowOf(service).isStoppedBySelf }
    }

    /** Перезапуск системой без активной сессии: сервис останавливается. */
    @Test
    fun systemRestartWhenIdleStopsService() {
        val (service, _) = startService(intent = null)

        waitUntil { shadowOf(service).isStoppedBySelf }
    }

    /** Перезапуск системой на паузе: уведомление «на паузе», сервис живёт. */
    @Test
    fun systemRestartWhenPausedShowsPausedNotification() {
        timerService.start()
        timerService.pause()

        val (service, _) = startService(intent = null)

        waitUntil { latestTitle() == context.getString(R.string.timer_paused) }
        assertEquals(false, shadowOf(service).isStoppedBySelf)
    }

    /** Таймаут foreground-сервиса: пауза и остановка. */
    @Test
    fun timeoutPausesTimerAndStops() {
        timerService.start()
        val (service, _) = startService()

        service.onTimeout(1)

        assertEquals(TimerState.PAUSED, timerService.state.value)
        assertTrue(shadowOf(service).isStoppedBySelf)
    }

    private companion object {
        const val WAIT_MILLIS = 5_000L
    }
}
