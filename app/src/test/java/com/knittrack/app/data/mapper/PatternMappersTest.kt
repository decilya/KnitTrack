package com.knittrack.app.data.mapper

import com.knittrack.app.data.local.entity.PatternEntity
import com.knittrack.app.data.local.entity.PatternRowEntity
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.Technique
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Маппинг сущностей Room в доменную схему. */
class PatternMappersTest {

    private val entity = PatternEntity(
        id = 5L,
        name = "Схема",
        technique = "CROCHET",
        direction = "ALTERNATING",
        isReversible = true
    )

    /** Ряды переносятся в схему. */
    @Test
    fun patternEntity_toDomain_mapsRows() {
        val rows = listOf(
            PatternRowEntity(id = 10L, patternId = 5L, rowNumber = 1),
            PatternRowEntity(id = 11L, patternId = 5L, rowNumber = 2)
        )
        val pattern = entity.toDomain(rows)
        assertEquals(5L, pattern.id.value)
        assertEquals("Схема", pattern.name.value)
        assertEquals(Technique.CROCHET, pattern.reading.technique)
        assertEquals(PatternDirection.ALTERNATING, pattern.reading.direction)
        assertTrue(pattern.reading.isReversible)
        assertEquals(2, pattern.content.rows.size)
        assertTrue(pattern.content.legend.isEmpty())
        assertTrue(pattern.content.repeats.isEmpty())
    }

    /** Схема без рядов маппится с пустым списком. */
    @Test
    fun patternEntity_toDomain_emptyRows() {
        val pattern = entity.toDomain(emptyList())
        assertTrue(pattern.content.rows.isEmpty())
    }

    /** Поля ряда переносятся. */
    @Test
    fun patternRowEntity_toDomain_mapsFields() {
        val row = PatternRowEntity(id = 10L, patternId = 5L, rowNumber = 3).toDomain()
        assertEquals(10L, row.id.value)
        assertEquals(3, row.rowNumber.value)
        assertTrue(row.operations.isEmpty())
    }

    /** Краткое описание берёт id и имя. */
    @Test
    fun patternEntity_toSummary_mapsIdAndName() {
        val summary = entity.toSummary()
        assertEquals(5L, summary.id.value)
        assertEquals("Схема", summary.name.value)
    }

}
