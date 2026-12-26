package com.knittrack.app.platform.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.knittrack.app.MainActivity
import com.knittrack.app.R
import com.knittrack.app.core.common.TimeProvider
import com.knittrack.app.core.common.formatElapsedTime
import com.knittrack.app.domain.service.TimerService
import com.knittrack.app.domain.service.TimerState
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first

/**
 * Показывает таймер в шторке обычным уведомлением, без foreground-сервиса.
 *
 * Сервис для точности не нужен: [TimerService] считает время от сохранённого
 * старта, поэтому гибель процесса его не сбивает. Секунды в уведомлении тоже
 * идут без приложения: их считает система (хронометр). Обновлять уведомление
 * нужно только при запуске, паузе, сбросе и смене сессии.
 */
@Singleton
class TimerNotifier @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val timerService: TimerService,
    private val timeProvider: TimeProvider
) {

    private val notificationManager = context.getSystemService(NotificationManager::class.java)

    /**
     * Следит за таймером, пока не отменят корутину.
     *
     * До восстановления таймера ничего не меняет: уведомление от прошлого
     * процесса ещё может быть верным.
     */
    suspend fun follow() {
        createChannel()
        timerService.isRestored.first { it }
        combine(timerService.state, timerService.elapsedTime) { state, _ ->
            // Старт различает две сессии подряд: при смене проекта IDLE между ними можно не увидеть.
            state to timerService.sessionStartTime
        }.distinctUntilChanged().collect { (state, _) -> show(state) }
    }

    private fun show(state: TimerState) {
        val elapsedSeconds = timerService.elapsedTime.value
        when (state) {
            TimerState.IDLE -> notificationManager.cancel(NOTIFICATION_ID)
            TimerState.RUNNING -> post(R.string.timer_running) {
                setUsesChronometer(true)
                setShowWhen(true)
                setWhen(timeProvider.currentTimeMillis() - elapsedSeconds * MILLIS_IN_SECOND)
            }
            TimerState.PAUSED -> post(R.string.timer_paused) {
                setShowWhen(false)
                setContentText(formatElapsedTime(elapsedSeconds))
            }
        }
    }

    private fun post(titleRes: Int, showTime: NotificationCompat.Builder.() -> Unit) {
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(context.getString(titleRes))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openAppIntent())
            .setOngoing(true)
            .apply(showTime)
            .build()
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    /** Возвращает в уже открытый экран, а не создаёт второй поверх него. */
    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** Низкая важность: таймер видно в шторке, но он не звучит и не вибрирует. */
    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.timer_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply { description = context.getString(R.string.timer_channel_description) }
        notificationManager.createNotificationChannel(channel)
    }

    /** Идентификаторы уведомления таймера. */
    companion object {
        /** Одно значение на все обновления, чтобы уведомление не размножалось. */
        const val NOTIFICATION_ID = 1001

        private const val CHANNEL_ID = "knittrack_timer_channel"
        private const val MILLIS_IN_SECOND = 1000L
    }
}
