package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Тесты для [SymbolCategory].
 */
class SymbolCategoryTest {

    /** Категория STANDARD восстанавливается по имени. */
    @Test
    fun fromNameOrDefault_withStandard_returnsStandard() {
        assertEquals(SymbolCategory.STANDARD, SymbolCategory.fromNameOrDefault("STANDARD"))
    }

    /** Категория CUSTOM восстанавливается по имени. */
    @Test
    fun fromNameOrDefault_withCustom_returnsCustom() {
        assertEquals(SymbolCategory.CUSTOM, SymbolCategory.fromNameOrDefault("CUSTOM"))
    }

    /** Неизвестное имя заменяется на STANDARD. */
    @Test
    fun fromNameOrDefault_withUnknown_returnsStandard() {
        assertEquals(SymbolCategory.STANDARD, SymbolCategory.fromNameOrDefault("UNKNOWN"))
    }

    /** Имена категорий не меняются: они хранятся в базе. */
    @Test
    fun name_isStable() {
        assertEquals("STANDARD", SymbolCategory.STANDARD.name)
        assertEquals("CUSTOM", SymbolCategory.CUSTOM.name)
    }
}
