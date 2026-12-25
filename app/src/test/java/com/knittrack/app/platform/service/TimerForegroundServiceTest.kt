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

    private fun startService(action: String?): Pair<TimerForegroundService, Int> {
        val service = Robolectric.buildService(TimerForegroundService::class.java).create().get()
        val intent = action?.let { Intent(context, TimerForegroundService::class.java).setAction(it) }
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

    /** ACTION_START: сервис уходит в foreground и запускает таймер; режим START_STICKY. */
    @Test
    fun startActionStartsForegroundAndTimer() {
        val (service, result) = startService(TimerForegroundService.ACTION_START)

        assertEquals(Service.START_STICKY, result)
        assertEquals(TimerForegroundService.NOTIFICATION_ID, shadowOf(service).lastForegroundNotificationId)
        assertEquals(TimerState.RUNNING, timerService.state.value)
    }

    /** Перезапуск системой без активной сессии: сервис останавливается. */
    @Test
    fun systemRestartWhenIdleStopsService() {
        val (service, _) = startService(action = null)

        waitUntil { shadowOf(service).isStoppedBySelf }
    }

    /** Перезапуск системой на паузе: уведомление «на паузе», сервис живёт. */
    @Test
    fun systemRestartWhenPausedShowsPausedNotification() {
        timerService.start()
        timerService.pause()

        val (service, _) = startService(action = null)

        waitUntil { latestTitle() == context.getString(R.string.timer_paused) }
        assertEquals(false, shadowOf(service).isStoppedBySelf)
    }

    /** Таймаут foreground-сервиса: пауза и остановка. */
    @Test
    fun timeoutPausesTimerAndStops() {
        val (service, _) = startService(TimerForegroundService.ACTION_START)

        service.onTimeout(1)

        assertEquals(TimerState.PAUSED, timerService.state.value)
        assertTrue(shadowOf(service).isStoppedBySelf)
    }

    private companion object {
        const val WAIT_MILLIS = 5_000L
    }
}
