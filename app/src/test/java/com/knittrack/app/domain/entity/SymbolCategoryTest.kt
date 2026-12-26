package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Test

/** [SymbolCategory] хранится в базе и бэкапе строкой. */
class SymbolCategoryTest {

    /** Имена — часть формата хранения; неизвестная строка даёт системный символ. */
    @Test
    fun namesAreStableAndRestored() {
        assertEquals(listOf("STANDARD", "CUSTOM"), SymbolCategory.entries.map { it.name })
        assertEquals(SymbolCategory.entries, SymbolCategory.entries.map { SymbolCategory.fromNameOrDefault(it.name) })
        assertEquals(SymbolCategory.STANDARD, SymbolCategory.fromNameOrDefault("UNKNOWN"))
    }
}
