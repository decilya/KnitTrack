package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Правила [PatternRowId]: ноль — маркер ещё не сохранённой записи. */
class PatternRowIdTest {

    /** Идентификатор сохранённой записи положителен. */
    @Test
    fun createRequiresPositiveValue() {
        assertEquals(42L, PatternRowId.create(42L).value)
        listOf(0L, -1L).forEach { assertThrows(IllegalArgumentException::class.java) { PatternRowId.create(it) } }
    }

    /** Разбор хранимого значения: ноль допустим, отрицательное — повреждённые данные. */
    @Test
    fun storedValueIsParsedSafely() {
        assertEquals(PatternRowId.ZERO, PatternRowId.createOrNull(0L))
        assertEquals(7L, PatternRowId.createOrNull(7L)?.value)
        assertNull(PatternRowId.createOrNull(-1L))
        assertEquals(PatternRowId.ZERO, PatternRowId.createOrDefault(-1L))
    }
}
