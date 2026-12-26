package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Правила [PatternName]. */
class PatternNameTest {

    /** Имя не пустое и не длиннее предела, общего с [ProjectName]. */
    @Test
    fun nameIsNotBlankAndLimited() {
        val longest = "a".repeat(PatternName.MAX_LENGTH)

        assertEquals(ProjectName.MAX_LENGTH, PatternName.MAX_LENGTH)
        assertEquals(longest, PatternName.create(longest).value)
        listOf("   ", longest + "a").forEach {
            assertThrows(IllegalArgumentException::class.java) { PatternName.create(it) }
            assertNull(PatternName.createOrNull(it))
        }
        assertEquals(PatternName.DEFAULT, PatternName.createOrDefault("   "))
    }
}
