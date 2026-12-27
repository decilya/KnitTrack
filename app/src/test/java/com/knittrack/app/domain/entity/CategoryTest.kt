package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Test

/** [Category] хранится в базе и бэкапе строкой. */
class CategoryTest {

    /** Имена — часть формата хранения; неизвестная строка даёт «Другое». */
    @Test
    fun namesAreStableAndRestored() {
        assertEquals(
            listOf("KNITTING", "CROCHET", "CROSS_STITCH", "BEADING", "MACRAME", "OTHER"),
            Category.entries.map { it.name }
        )
        assertEquals(Category.entries, Category.entries.map { Category.fromNameOrDefault(it.name) })
        assertEquals(Category.OTHER, Category.fromNameOrDefault("UNKNOWN"))
    }
}
