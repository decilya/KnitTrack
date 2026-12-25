package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Юнит-тесты для [ThemeMode].
 *
 * Покрываем контракт [ThemeMode.fromString]:
 * - корректное восстановление из канонических имён;
 * - fallback на [ThemeMode.SYSTEM] при неизвестных значениях;
 * - регистрозависимость;
 * - устойчивость к пустым строкам и пробелам.
 *
 * Отдельно фиксируем порядок [ThemeMode.entries] и значения name —
 * они идут в DataStore как строки и должны быть стабильны между версиями.
 */
class ThemeModeTest {

    // ---------- Валидные значения ----------

    /** SYSTEM восстанавливается по каноническому имени. */
    @Test
    fun fromStringRestoresSYSTEMFromCanonicalName() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromString("SYSTEM"))
    }

    /** LIGHT восстанавливается по каноническому имени. */
    @Test
    fun fromStringRestoresLIGHTFromCanonicalName() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromString("LIGHT"))
    }

    /** DARK восстанавливается по каноническому имени. */
    @Test
    fun fromStringRestoresDARKFromCanonicalName() {
        assertEquals(ThemeMode.DARK, ThemeMode.fromString("DARK"))
    }

    // ---------- Fallback ----------

    /** Неизвестное значение даёт SYSTEM. */
    @Test
    fun fromStringFallsBackToSYSTEMOnUnknownValue() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromString("INVALID"))
    }

    /** Пустая строка даёт SYSTEM. */
    @Test
    fun fromStringFallsBackToSYSTEMOnEmptyString() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromString(""))
    }

    /** Строка из пробелов даёт SYSTEM. */
    @Test
    fun fromStringFallsBackToSYSTEMOnWhitespace() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromString("   "))
    }

    /** Регистр важен: строчное имя даёт SYSTEM. */
    @Test
    fun fromStringIsCaseSensitiveLowercaseFallsBackToSYSTEM() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromString("system"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromString("light"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromString("dark"))
    }

    /** Имя с пробелом в конце даёт SYSTEM. */
    @Test
    fun fromStringDoesNotTrimTrailingSpaceFallsBackToSYSTEM() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromString("SYSTEM "))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromString(" SYSTEM"))
    }

    // ---------- Контракт enum ----------

    /** Три режима темы идут в неизменном порядке. */
    @Test
    fun entriesContainThreeModesInStableOrder() {
        assertEquals(
            listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK),
            ThemeMode.entries.toList()
        )
    }

    /** Имена совпадают со строками, хранящимися в DataStore. */
    @Test
    fun nameValuesMatchCanonicalStringsStoredInDataStore() {
        assertEquals("SYSTEM", ThemeMode.SYSTEM.name)
        assertEquals("LIGHT", ThemeMode.LIGHT.name)
        assertEquals("DARK", ThemeMode.DARK.name)
    }

    /** fromString обратна свойству name. */
    @Test
    fun fromStringIsInverseOfNameForAllEntries() {
        ThemeMode.entries.forEach { mode ->
            assertEquals(mode, ThemeMode.fromString(mode.name))
        }
    }
}
