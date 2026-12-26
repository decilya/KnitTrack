package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Test

/** [ThemeMode] хранится в DataStore и бэкапе строкой. */
class ThemeModeTest {

    /** Имена режимов — часть формата хранения. */
    @Test
    fun storedNamesAreStable() {
        assertEquals(listOf("SYSTEM", "LIGHT", "DARK"), ThemeMode.entries.map { it.name })
        assertEquals(ThemeMode.entries, ThemeMode.entries.map { ThemeMode.fromString(it.name) })
    }

    /** Неизвестная строка даёт системную тему; регистр и пробелы не прощаются. */
    @Test
    fun unknownNameFallsBackToSystem() {
        listOf("INVALID", "", "   ", "dark", "DARK ").forEach { assertEquals(it, ThemeMode.SYSTEM, ThemeMode.fromString(it)) }
    }
}
