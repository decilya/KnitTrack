package com.knittrack.app.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

/** Формат времени таймера. */
class ElapsedTimeFormatTest {

    /** Часы, минуты и секунды дополняются нулями. */
    @Test
    fun padsEveryPart() {
        assertEquals("01:02:03", formatElapsedTime(3_723L))
    }

    /** Больше ста часов не обрезается. */
    @Test
    fun keepsLongDurations() {
        assertEquals("100:00:00", formatElapsedTime(360_000L))
    }
}
