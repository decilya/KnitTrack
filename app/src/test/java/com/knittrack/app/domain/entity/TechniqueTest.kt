package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Test

/** [Technique] хранится в базе и бэкапе строкой. */
class TechniqueTest {

    /** Имена — часть формата хранения; неизвестная строка даёт спицы. */
    @Test
    fun namesAreStableAndRestored() {
        assertEquals(listOf("KNITTING", "CROCHET", "CROSS_STITCH", "BEADING"), Technique.entries.map { it.name })
        assertEquals(Technique.entries, Technique.entries.map { Technique.fromNameOrDefault(it.name) })
        assertEquals(Technique.KNITTING, Technique.fromNameOrDefault("UNKNOWN"))
    }
}
