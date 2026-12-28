package com.knittrack.app.platform.timer

import com.knittrack.app.core.common.TimeProvider
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.model.ClockReading
import com.knittrack.app.domain.model.TimerSnapshot
import com.knittrack.app.domain.repository.TimerSnapshotRepository
import com.knittrack.app.domain.service.TimerService
import com.knittrack.app.domain.service.TimerState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import javax.inject.Inject

/**
 * Таймер, который переживает смерть процесса и перезагрузку телефона.
 *
 * Идущая сессия целиком лежит в [session]; как считать её время, знает [TimerSnapshot].
 * Здесь остаются тики раз в секунду и запись в [TimerSnapshotRepository]: при старте, паузе,
 * сбросе и раз в минуту на ходу. Минутная запись нужна на случай, когда телефон
 * выключился, а часы потом перевели назад: теряется не больше минуты.
 */
class TimerServiceImpl @Inject constructor(
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher,
    private val timeProvider: TimeProvider,
    private val snapshotRepository: TimerSnapshotRepository
) : TimerService {

    private val _elapsedTime = MutableStateFlow(0L)
    override val elapsedTime: StateFlow<Long> = _elapsedTime.asStateFlow()

    private val _state = MutableStateFlow(TimerState.IDLE)
    override val state: StateFlow<TimerState> = _state.asStateFlow()

    private val _isRestored = MutableStateFlow(false)
    override val isRestored: StateFlow<Boolean> = _isRestored.asStateFlow()

    /** Начало сессии по обычным часам. Пауза его не меняет: это `Session.startTimestamp`. */
    private val _sessionStartTime = MutableStateFlow(0L)
    override val sessionStartTime: StateFlow<Long> = _sessionStartTime.asStateFlow()

    /** Идущая сессия; `null` — таймер остановлен. */
    @Volatile
    private var session: TimerSnapshot? = null

    private var job: Job? = null

    private val scope = CoroutineScope(dispatcher + SupervisorJob())

    /** Смены сессии и тики идут по одному: иначе запоздалый тик вернул бы время сброшенной сессии. */
    private val sessionLock = Any()

    /** Записи идут по одной, и каждая берёт свежее [session]: поздняя не вернёт сброшенную сессию. */
    private val persistLock = Mutex()

    init {
        scope.launch { restore() }
    }

    override fun start() = synchronized(sessionLock) {
        if (job?.isActive != true) run()
    }

    private fun run() {
        val now = readClock()
        val started = session?.measured(now, TimerState.RUNNING)
            ?: TimerSnapshot(TimerState.RUNNING, now.wallClock, elapsedMillis = 0L, measuredAt = now)
        show(started, now)
        scope.launch { persist() }
        startTicking()
    }

    /** Ставит на паузу. Остановленный или уже стоящий таймер не меняется. */
    override fun pause() = synchronized(sessionLock) {
        session?.takeIf { it.state == TimerState.RUNNING }?.let(::pause) ?: Unit
    }

    private fun pause(running: TimerSnapshot) {
        job?.cancel()
        val now = readClock()
        show(running.measured(now, TimerState.PAUSED), now)
        scope.launch { persist() }
    }

    override fun reset(): Unit = synchronized(sessionLock) {
        job?.cancel()
        session = null
        _state.value = TimerState.IDLE
        _sessionStartTime.value = 0L
        _elapsedTime.value = 0L
        scope.launch { persist() }
    }

    private fun readClock() = ClockReading(
        monotonic = timeProvider.elapsedRealtime(),
        wallClock = timeProvider.currentTimeMillis(),
        bootCount = timeProvider.bootCount()
    )

    private fun show(snapshot: TimerSnapshot, now: ClockReading) {
        session = snapshot
        // Время первым: кто следит за началом и состоянием, прочитает его уже верным.
        _elapsedTime.value = snapshot.elapsedAt(now) / MILLIS_IN_SECOND
        _sessionStartTime.value = snapshot.sessionStartTime
        _state.value = snapshot.state
    }

    private fun startTicking() {
        job = scope.launch {
            var ticks = 0
            while (isActive) {
                tick()
                delay(MILLIS_IN_SECOND)
                if (++ticks % TICKS_BETWEEN_SAVES == 0) persist()
            }
        }
    }

    private fun tick() = synchronized(sessionLock) {
        session?.let { _elapsedTime.value = it.elapsedAt(readClock()) / MILLIS_IN_SECOND }
    }

    private suspend fun restore() {
        try {
            val saved = snapshotRepository.find() ?: return
            resume(saved)
            if (session != saved) persist()
        } finally {
            _isRestored.value = true
        }
    }

    /** Поднимает сохранённую сессию, если за это время не начали новую. */
    private fun resume(saved: TimerSnapshot) = synchronized(sessionLock) {
        if (session == null) {
            val now = readClock()
            val restored = saved.restored(now)
            show(restored, now)
            if (restored.state == TimerState.RUNNING) startTicking()
        }
    }

    /** Записывает текущую сессию или стирает запись, если таймер остановлен. Сбой не мешает счёту. */
    private suspend fun persist() = persistLock.withLock {
        val current = session
        val result = if (current == null) {
            snapshotRepository.clear()
        } else {
            snapshotRepository.save(current.measured(readClock()))
        }
        result.onError { Timber.e(it.cause, "Не удалось сохранить таймер: %s", it.code) }
    }

    private companion object {
        const val MILLIS_IN_SECOND = 1_000L
        const val TICKS_BETWEEN_SAVES = 60
    }
}
