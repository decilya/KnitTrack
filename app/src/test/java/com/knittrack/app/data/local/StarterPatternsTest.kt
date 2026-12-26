package com.knittrack.app.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

/** Готовые схемы как узоры: по ним должно получаться полотно, а не набор значков. */
class StarterPatternsTest {

    /** Сколько петель символ забирает с левой спицы и сколько оставляет на правой. */
    private data class Stitch(val takes: Int, val makes: Int, val columns: Int)

    private val single = Stitch(takes = 1, makes = 1, columns = 1)
    private val stitches = mapOf(
        "K" to single, "P" to single, "DC" to single, "CH" to single,
        "O" to Stitch(takes = 0, makes = 1, columns = 1),
        "K2tog" to Stitch(takes = 2, makes = 1, columns = 1),
        "SSK" to Stitch(takes = 2, makes = 1, columns = 1),
        "CDD" to Stitch(takes = 3, makes = 1, columns = 1),
        "C4F" to Stitch(takes = 4, makes = 4, columns = 4),
        "C4B" to Stitch(takes = 4, makes = 4, columns = 4),
        "C6F" to Stitch(takes = 6, makes = 6, columns = 6)
    )

    /** Убавки и накиды уравновешены: число петель в каждом ряду схемы одно и то же. */
    @Test
    fun everyRowKeepsStitchCount() {
        STARTER_PATTERNS.forEach { pattern ->
            val counts = pattern.rows.flatMap { row ->
                val used = row.map { stitches.getValue(it.code) }
                listOf(used.sumOf { it.takes }, used.sumOf { it.makes }, used.sumOf { it.columns })
            }
            assertEquals("Петли расходятся: ${pattern.chart}", 1, counts.toSet().size)
        }
    }

    /** Общий uuid склеил бы две схемы в одну. */
    @Test
    fun everyPatternHasItsOwnUuid() {
        assertEquals(STARTER_PATTERNS.size, STARTER_PATTERNS.map { it.uuid }.toSet().size)
    }
}
