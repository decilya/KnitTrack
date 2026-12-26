package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Test

/** Хранение и смысл [PatternDirection]. */
class PatternDirectionTest {

    /** Имена — часть формата хранения; неизвестная строка даёт чтение слева направо. */
    @Test
    fun namesAreStableAndRestored() {
        assertEquals(listOf("LTR", "RTL", "ALTERNATING"), PatternDirection.entries.map { it.name })
        assertEquals(PatternDirection.entries, PatternDirection.entries.map { PatternDirection.fromNameOrDefault(it.name) })
        assertEquals(PatternDirection.LTR, PatternDirection.fromNameOrDefault("UNKNOWN"))
    }

    /** Только попеременное чтение зависит от места ряда. */
    @Test
    fun directionAt_isDecidedByEachConstant() {
        val unused = { error("индекс не должен запрашиваться") }

        assertEquals(PatternDirection.LTR, PatternDirection.LTR.directionAt(unused))
        assertEquals(PatternDirection.RTL, PatternDirection.RTL.directionAt(unused))
        assertEquals(PatternDirection.RTL, PatternDirection.ALTERNATING.directionAt { 0 })
        assertEquals(PatternDirection.LTR, PatternDirection.ALTERNATING.directionAt { 1 })
    }
}
