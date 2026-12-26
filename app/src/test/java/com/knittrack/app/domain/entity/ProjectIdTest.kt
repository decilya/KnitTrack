package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Правила [ProjectId]: ноль — маркер ещё не сохранённой записи. */
class ProjectIdTest {

    /** Идентификатор сохранённой записи положителен. */
    @Test
    fun createRequiresPositiveValue() {
        assertEquals(42L, ProjectId.create(42L).value)
        listOf(0L, -1L).forEach { assertThrows(IllegalArgumentException::class.java) { ProjectId.create(it) } }
    }

    /** Разбор хранимого значения: ноль допустим, отрицательное — повреждённые данные. */
    @Test
    fun storedValueIsParsedSafely() {
        assertEquals(ProjectId.ZERO, ProjectId.createOrNull(0L))
        assertEquals(7L, ProjectId.createOrNull(7L)?.value)
        assertNull(ProjectId.createOrNull(-1L))
        assertEquals(ProjectId.ZERO, ProjectId.createOrDefault(-1L))
    }
}
