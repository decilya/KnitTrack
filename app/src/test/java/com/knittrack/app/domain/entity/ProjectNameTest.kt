package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Правила [ProjectName]. */
class ProjectNameTest {

    /** Пробелы по краям отбрасываются. */
    @Test
    fun nameIsTrimmed() {
        assertEquals("Шарф", ProjectName.create("   Шарф   ").value)
        assertEquals("Шарф", ProjectName.createOrNull("  Шарф  ")?.value)
    }

    /** Имя не пустое и не длиннее предела; повреждённое значение заменяется запасным. */
    @Test
    fun nameIsNotBlankAndLimited() {
        val longest = "а".repeat(ProjectName.MAX_LENGTH)

        assertEquals(longest, ProjectName.create(longest).value)
        listOf("", "   ", longest + "а").forEach {
            assertThrows(IllegalArgumentException::class.java) { ProjectName.create(it) }
            assertNull(ProjectName.createOrNull(it))
        }
        assertEquals(ProjectName.DEFAULT, ProjectName.createOrDefault("   "))
    }
}
