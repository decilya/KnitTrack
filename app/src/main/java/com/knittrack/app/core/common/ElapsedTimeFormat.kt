package com.knittrack.app.core.common

import java.util.Locale

private const val SECONDS_IN_HOUR = 3600
private const val SECONDS_IN_MINUTE = 60

/**
 * Форматирует секунды в `HH:MM:SS` для экрана таймера и уведомления.
 *
 * `Locale.US` — чтобы цифры были обычными и там, где локаль пишет их иначе.
 */
fun formatElapsedTime(seconds: Long): String = String.format(
    Locale.US,
    "%02d:%02d:%02d",
    seconds / SECONDS_IN_HOUR,
    seconds % SECONDS_IN_HOUR / SECONDS_IN_MINUTE,
    seconds % SECONDS_IN_MINUTE
)
