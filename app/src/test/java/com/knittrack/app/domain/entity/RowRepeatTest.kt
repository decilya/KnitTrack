package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Место в повторе узора. */
class RowRepeatTest {

    private val everySix = RowRepeat.create(6)

    private fun at(knitted: Int) = everySix.at(RowCount.create(knitted))

    /** Ряд 21 при повторе в 6 рядов — третий ряд четвёртого повтора; повтор кончается шестым рядом. */
    @Test
    fun positionFollowsKnittedRows() {
        assertNull(at(0))
        assertEquals(RepeatPosition(row = 1, rowsInRepeat = 6, repeat = 1), at(1))
        assertEquals(RepeatPosition(row = 6, rowsInRepeat = 6, repeat = 1), at(6))
        assertEquals(RepeatPosition(row = 1, rowsInRepeat = 6, repeat = 2), at(7))
        assertEquals(RepeatPosition(row = 3, rowsInRepeat = 6, repeat = 4), at(21))
        assertEquals(listOf(6, 12), (1..13).filter { at(it)?.isLastRow == true })
    }

    /** Повтора в ноль рядов не бывает. */
    @Test
    fun repeatHasBounds() {
        assertEquals(listOf(null, null, null), listOf(-1, 0, 1_001).map(RowRepeat::createOrNull))
    }
}
