package com.knittrack.app.presentation.common

import com.knittrack.app.domain.entity.Duration
import org.junit.Assert.assertEquals
import org.junit.Test

/** Время, набранное часами и минутами. */
class DurationFormTest {

    private val measured = Duration.create(5_459L)

    /** Нетронутое время не теряет секунды, исправленное считается заново. */
    @Test
    fun formBecomesDuration() {
        val form = DurationForm.of(measured)

        assertEquals(DurationForm("1", "30"), form)
        assertEquals(measured, form.toDuration(measured))
        assertEquals(Duration.create(2_700L), DurationForm("", "45").toDuration(measured))
    }

    /** Не время — не принимается. */
    @Test
    fun wrongTimeIsRejected() {
        val wrong = listOf(DurationForm("1", "60"), DurationForm("-1", "0"), DurationForm("1,5", ""), DurationForm("1000", "0"))

        assertEquals(wrong.map { null }, wrong.map { it.toDuration(measured) })
    }
}
