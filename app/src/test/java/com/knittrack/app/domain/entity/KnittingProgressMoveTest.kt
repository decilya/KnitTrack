package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Ряд схемы идёт вслед за счётчиком рядов. */
class KnittingProgressMoveTest {

    private val rows = (1..4).map { PatternRow(PatternRowId.create(it.toLong()), RowNumber.create(it)) }

    private fun move(from: Long?, delta: Int, knittedRows: Int, rows: List<PatternRow> = this.rows): Long? =
        KnittingProgress(PatternId.create(1L), from?.let(PatternRowId::create))
            .rowAfterMove(rows, delta, RowCount.create(knittedRows))?.value

    /** Первый «+1» начинает схему, после последнего ряда она повторяется. */
    @Test
    fun forwardStartsAndRepeatsChart() {
        assertEquals(1L, move(from = null, delta = 1, knittedRows = 1))
        assertEquals(3L, move(from = 2L, delta = 1, knittedRows = 2))
        assertEquals(1L, move(from = 4L, delta = 1, knittedRows = 5))
    }

    /** «−» отменяет «+1» и на стыке повторов, и на самом первом ряду. */
    @Test
    fun backwardUndoesForward() {
        assertEquals(2L, move(from = 3L, delta = -1, knittedRows = 2))
        assertEquals(4L, move(from = 1L, delta = -1, knittedRows = 4))
        assertNull(move(from = 1L, delta = -1, knittedRows = 0))
    }

    /** Место в схеме, набранное до общего счётчика, не теряется при нулевом счёте. */
    @Test
    fun zeroCountKeepsPlaceInsideChart() {
        assertEquals(3L, move(from = 4L, delta = -1, knittedRows = 0))
    }

    /** Неначатую схему назад не сдвинуть, в пустой схеме рядов нет. */
    @Test
    fun nothingToMove() {
        assertNull(move(from = null, delta = -1, knittedRows = 7))
        assertNull(move(from = null, delta = 1, knittedRows = 1, rows = emptyList()))
    }

    /** Сброс сессии возвращает схему сразу на несколько рядов, даже через начало повтора. */
    @Test
    fun severalRowsAtOnce() {
        assertEquals(3L, move(from = 1L, delta = -6, knittedRows = 3))
    }
}
