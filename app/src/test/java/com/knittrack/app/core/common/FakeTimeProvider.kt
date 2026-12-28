package com.knittrack.app.core.common

import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Фейковый провайдер времени для тестов.
 * Позволяет независимо управлять wall clock и monotonic временем.
 *
 * [onRead] срабатывает при чтении монотонных часов: так тест вмешивается посреди тика.
 * Поля помечены @Volatile, чтобы изменения были видимы между потоками теста
 * (например, при запуске нескольких тестов на разных диспетчерах).
 */
class FakeTimeProvider(
    @Volatile var wallClock: Long = 1_000L,
    @Volatile var monotonic: Long = 0L,
    private val zone: ZoneId = ZoneOffset.UTC,
    @Volatile var bootCount: Int = 1,
    @Volatile var onRead: () -> Unit = {}
) : TimeProvider {
    override fun currentTimeMillis(): Long = wallClock
    override fun elapsedRealtime(): Long = monotonic.also { onRead() }
    override fun bootCount(): Int = bootCount
    override fun zone(): ZoneId = zone
}
