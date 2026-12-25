package com.knittrack.app.platform.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.knittrack.app.MainActivity
import com.knittrack.app.R
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.service.TimerService
import com.knittrack.app.domain.service.TimerState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import com.knittrack.app.core.common.formatElapsedTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject
import timber.log.Timber

/**
 * Foreground-сервис для отображения уведомления с работающим таймером.
 *
 * ## Зачем нужен foreground-сервис
 *
 * Android убивает обычные фоновые процессы через несколько минут после
 * сворачивания приложения. Foreground-сервис (с постоянно видимым
 * уведомлением) защищён от этого: система знает, что пользователь видит
 * работу сервиса, и не убивает его без явного согласия.
 *
 * Это критично для таймера: пользователь может свернуть приложение
 * на 2 часа вязания, и таймер должен продолжать идти.
 *
 * ## Жизненный цикл
 *
 * - [onCreate] — создаёт канал уведомлений (Android 8+ требует канал
 *   до первого notify).
 * - [onStartCommand] — показывает уведомление и следит за таймером.
 *   Когда таймер сброшен, сервис останавливает себя сам.
 * - [onDestroy] — отменяет serviceScope, чтобы не утекали корутины.
 *
 * ## START_STICKY и перезапуск после убийства
 *
 * Возвращаем START_STICKY — если система убьёт процесс (низкая память,
 * Doze mode), она попытается перезапустить сервис с intent == null.
 *
 * Важно (Android 8+): если сервис был запущен через
 * startForegroundService(), он обязан вызвать startForeground()
 * в течение 5 секунд после запуска, иначе система убьёт его с ANR.
 * Именно поэтому случай intent == null обязан вызвать
 * startForeground() — иначе будет краш на всех Android 8+.
 *
 * ## Что сервис НЕ делает
 *
 * - Не запускает таймер и не хранит его состояние — это ответственность [TimerService].
 * - Не пересчитывает elapsedTime — подписывается на готовый StateFlow.
 * - Не пишет в БД — этим занимается SaveSessionService по явному действию.
 */
@AndroidEntryPoint
class TimerForegroundService : Service() {

    /**
     * Менеджер таймера — источник [TimerService.elapsedTime].
     * Инжектится Hilt через @AndroidEntryPoint (конструкторная инъекция
     * для Android Service не поддерживается).
     */
    @Inject lateinit var timerManager: TimerService

    /**
     * IO-диспетчер для фоновых операций сервиса.
     *
     * Используется в serviceScope, потому что коллекция
     * [TimerService.elapsedTime] и обновление уведомления — потенциально
     * блокирующие операции (binder IPC, работа с NotificationManager).
     * На Main-диспетчере это могло бы дёргать UI.
     */
    @Inject @IoDispatcher lateinit var ioDispatcher: CoroutineDispatcher

    /**
     * Scope сервиса — живёт от [onCreate] до [onDestroy].
     *
     * SupervisorJob изолирует падения дочерних корутин: если один
     * collect упадёт, остальные не отменятся.
     *
     * Отменяется в [onDestroy] через serviceScope.cancel().
     *
     * `by lazy` обязателен: [ioDispatcher] инжектится Hilt только в `onCreate`,
     * обращение к нему из инициализатора поля роняло сервис при создании.
     */
    private val serviceScope by lazy { CoroutineScope(SupervisorJob() + ioDispatcher) }
    private var collectJob: Job? = null

    /**
     * Менеджер уведомлений Android.
     * by lazy — создаётся при первом обращении, не в конструкторе,
     * потому что getSystemService() доступен только после onCreate.
     */
    private val notificationManager by lazy {
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    /** Действия и идентификаторы foreground-сервиса. */
    companion object {
        /**
         * Идентификатор уведомления. Одно и то же значение — чтобы
         * notificationManager.notify обновлял существующее уведомление,
         * а не создавал новое каждый тик.
         */
        const val NOTIFICATION_ID = 1001

        /** Идентификатор канала уведомлений (Android 8+). */
        const val CHANNEL_ID = "knittrack_timer_channel"
    }

    /**
     * Вызывается при создании сервиса.
     *
     * Создаёт канал уведомлений, если его ещё нет. Без канала первый
     * вызов notify на Android 8+ приведёт к тому, что уведомление
     * не покажется (система молча проигнорирует).
     */
    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    /**
     * Показывает уведомление и следит за таймером, пока он не сброшен.
     *
     * Вызывается и при запуске таймера с экрана, и при перезапуске системой
     * после убийства процесса (`intent == null`, START_STICKY): в обоих
     * случаях источник истины — [TimerService], поэтому путь один.
     *
     * `startForeground` обязан идти первым: без него система завершит
     * процесс через 5 секунд.
     */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServiceCompat.startForeground(this, NOTIFICATION_ID, initialNotification(), foregroundServiceType())
        followTimer(startId)
        return START_STICKY
    }

    /**
     * Обновляет уведомление вслед за таймером и останавливает сервис при сбросе.
     *
     * `stopSelf(startId)` не остановит сервис, если тем временем пришёл новый
     * запуск: сброс и старт следующей сессии идут подряд при смене проекта.
     */
    private fun followTimer(startId: Int) {
        collectJob?.cancel()
        collectJob = serviceScope.launch {
            timerManager.isRestored.first { it }
            combine(timerManager.state, timerManager.elapsedTime, ::Pair).collect { (state, elapsed) ->
                if (state == TimerState.IDLE) {
                    stopSelf(startId)
                } else {
                    notificationManager.notify(NOTIFICATION_ID, timerNotification(state, elapsed))
                }
            }
        }
    }

    /** До восстановления таймера время неизвестно, поэтому `00:00:00` не показывается. */
    private fun initialNotification(): Notification =
        if (timerManager.isRestored.value) {
            timerNotification(timerManager.state.value, timerManager.elapsedTime.value)
        } else {
            createNotification(title = getString(R.string.timer_channel_name), text = null)
        }

    private fun timerNotification(state: TimerState, elapsed: Long): Notification {
        val titleRes = if (state == TimerState.PAUSED) R.string.timer_paused else R.string.timer_running
        return createNotification(title = getString(titleRes), text = formatElapsedTime(elapsed))
    }

    /**
     * Вызывается системой, если foreground-сервис не уложился в таймаут
     * для своего типа. Для `specialUse` таймаута нет (Android 15).
     * Если сюда попали — тип в манифесте не совпадает с типом,
     * переданным в startForeground(). На всякий случай ставим таймер
     * на паузу и останавливаемся.
     */
    override fun onTimeout(startId: Int) {
        Timber.w(
            "Foreground service timeout on API %d. " +
            "Timer paused gracefully.",
            Build.VERSION.SDK_INT
        )
        collectJob?.cancel()
        timerManager.pause()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /**
     * Вызывается при уничтожении сервиса.
     *
     * Отменяем serviceScope, чтобы:
     * - Прекратилась коллекция [TimerService.elapsedTime] (иначе утечка).
     * - Отменились все запущенные корутины.
     * - Освободились связанные ресурсы.
     */
    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    /**
     * Сервис не поддерживает binding — используется только через
     * startService() / startForegroundService().
     */
    override fun onBind(intent: Intent?): IBinder? = null

    /**
     * API 34+ требует тип, совпадающий с манифестом (`specialUse`).
     * Ниже 34 тип в [ServiceCompat.startForeground] не передаётся.
     */
    private fun foregroundServiceType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }

    /**
     * Создаёт канал уведомлений для Android 8+ (API 26).
     *
     * IMPORTANCE_LOW — уведомление показывается в шторке, но не звучит
     * и не вибрирует при обновлении. Важно, потому что уведомление
     * обновляется каждую секунду — при IMPORTANCE_DEFAULT это
     * превратилось бы в непрерывный поток вибраций.
     */
    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.timer_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.timer_channel_description)
        }
        notificationManager.createNotificationChannel(channel)
    }

    /**
     * Создаёт объект уведомления для отображения в шторке.
     *
     * @param title Заголовок уведомления (например, «Таймер работает»).
     * @param text Время «00:15:30» или `null`, если оно ещё неизвестно.
     * @return Настроенный [Notification] для startForeground или notify.
     *
     * Особенности:
     * - PendingIntent.getActivity — открывает [MainActivity] при тапе.
     * - FLAG_IMMUTABLE — обязателен для Android 12+, иначе SecurityException.
     * - setOngoing(true) — уведомление нельзя смахнуть жестом.
     * - Иконка ic_launcher_foreground — стандартная, требуется для
     *   foreground-сервиса (маленькая монохромная).
     */
    private fun createNotification(title: String, text: String?): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }
}
