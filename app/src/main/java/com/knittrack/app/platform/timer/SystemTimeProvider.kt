package com.knittrack.app.platform.timer

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.knittrack.app.core.common.TimeProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Продакшн-реализация [TimeProvider] на системных часах Android.
 *
 * - [currentTimeMillis] → [System.currentTimeMillis] (wall clock, для БД).
 * - [elapsedRealtime] → [SystemClock.elapsedRealtime] (монотонное, для таймера).
 *
 * Находится в platform-слое, потому что зависит от Android SDK.
 * Для KMP-Desktop будет отдельная реализация (System.nanoTime / 1_000_000).
 */
@Singleton
class SystemTimeProvider @Inject constructor(
    @param:ApplicationContext private val context: Context
) : TimeProvider {

    override fun currentTimeMillis(): Long = System.currentTimeMillis()

    override fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()

    /** Если система не сообщает номер, он всегда одинаковый, и перезагрузку выдают монотонные часы. */
    override fun bootCount(): Int =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, UNKNOWN_BOOT)

    override fun zone(): ZoneId = ZoneId.systemDefault()

    private companion object {
        const val UNKNOWN_BOOT = -1
    }
}
