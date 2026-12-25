package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Тесты для [PatternDirection].
 */
class PatternDirectionTest {

    /** Имя LTR восстанавливается. */
    @Test
    fun fromNameOrDefault_withLtr_returnsLtr() {
        assertEquals(PatternDirection.LTR, PatternDirection.fromNameOrDefault("LTR"))
    }

    /** Имя RTL восстанавливается. */
    @Test
    fun fromNameOrDefault_withRtl_returnsRtl() {
        assertEquals(PatternDirection.RTL, PatternDirection.fromNameOrDefault("RTL"))
    }

    /** Имя ALTERNATING восстанавливается. */
    @Test
    fun fromNameOrDefault_withAlternating_returnsAlternating() {
        assertEquals(PatternDirection.ALTERNATING, PatternDirection.fromNameOrDefault("ALTERNATING"))
    }

    /** Неизвестное имя заменяется на LTR. */
    @Test
    fun fromNameOrDefault_withUnknown_returnsLtr() {
        assertEquals(PatternDirection.LTR, PatternDirection.fromNameOrDefault("UNKNOWN"))
    }

    /** Имена значений не меняются: они хранятся в базе. */
    @Test
    fun name_isStable() {
        assertEquals("LTR", PatternDirection.LTR.name)
        assertEquals("RTL", PatternDirection.RTL.name)
        assertEquals("ALTERNATING", PatternDirection.ALTERNATING.name)
    }

    /** Направление ряда определяет сама константа; индекс нужен только чередованию. */
    @Test
    fun directionAt_isDecidedByEachConstant() {
        val unused = { error("индекс не должен запрашиваться") }

        assertEquals(PatternDirection.LTR, PatternDirection.LTR.directionAt(unused))
        assertEquals(PatternDirection.RTL, PatternDirection.RTL.directionAt(unused))
        assertEquals(PatternDirection.LTR, PatternDirection.ALTERNATING.directionAt { 0 })
        assertEquals(PatternDirection.RTL, PatternDirection.ALTERNATING.directionAt { 1 })
    }
}
