package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Правила [PatternId]: ноль — маркер ещё не сохранённой записи. */
class PatternIdTest {

    /** Идентификатор сохранённой записи положителен. */
    @Test
    fun createRequiresPositiveValue() {
        assertEquals(42L, PatternId.create(42L).value)
        listOf(0L, -1L).forEach { assertThrows(IllegalArgumentException::class.java) { PatternId.create(it) } }
    }

    /** Разбор хранимого значения: ноль допустим, отрицательное — повреждённые данные. */
    @Test
    fun storedValueIsParsedSafely() {
        assertEquals(PatternId.ZERO, PatternId.createOrNull(0L))
        assertEquals(7L, PatternId.createOrNull(7L)?.value)
        assertNull(PatternId.createOrNull(-1L))
        assertEquals(PatternId.ZERO, PatternId.createOrDefault(-1L))
    }
}
