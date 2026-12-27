package com.knittrack.app.domain.entity

import com.knittrack.app.domain.model.ProjectStatistics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Темп вязания и прогноз. */
class KnittingPaceTest {

    private fun session(minutes: Long, rows: Int) = Session(
        projectId = ProjectId.create(1L), startTimestamp = 0L, endTimestamp = 0L,
        durationSeconds = Duration.create(minutes * 60), rowCount = RowCount.create(rows), updatedAt = 0L
    )

    private val threeSessions = listOf(session(30, 6), session(60, 10), session(30, 8))

    /** Ряды без времени и время без рядов скорость не меняют. */
    @Test
    fun paceCountsOnlyMeasuredSessions() {
        val withGaps = threeSessions + session(0, 100) + session(600, 0)

        assertEquals(12.0, KnittingPace.of(threeSessions)?.rowsPerHour)
        assertEquals(KnittingPace.of(threeSessions), KnittingPace.of(withGaps))
    }

    /** Трёх сессий ещё нет, если у одной нет времени. */
    @Test
    fun paceNeedsThreeMeasuredSessions() {
        assertNull(KnittingPace.of(emptyList()))
        assertNull(KnittingPace.of(listOf(session(30, 6), session(60, 10), session(0, 8))))
    }

    /** Остаток времени — до минуты вверх; медленный темп не превращается в ноль. */
    @Test
    fun timeLeftFollowsPace() {
        val slow = KnittingPace.of(List(3) { session(120, 1) })

        assertEquals(Duration.create(3 * 3_600L), forecast(rowsLeft = 36, KnittingPace.of(threeSessions)))
        assertEquals(Duration.create(20 * 3_600L), forecast(rowsLeft = 10, slow))
        assertEquals(Duration.create(9 * 60L), forecast(rowsLeft = 1, KnittingPace.of(List(3) { session(60, 7) })))
        assertNull(forecast(rowsLeft = null, slow))
        assertNull(forecast(rowsLeft = 10, pace = null))
    }

    /** Связали больше цели — остаток ноль. */
    @Test
    fun rowsLeftIsNeverNegative() {
        fun left(rows: Int, target: Int?) =
            ProjectTotals(rows = RowCount.create(rows), targetRows = target?.let(RowCount::create)).rowsLeft

        assertEquals(
            listOf(RowCount.create(60), RowCount.ZERO, null, null),
            listOf(left(40, 100), left(120, 100), left(40, null), left(40, 0))
        )
    }

    private fun forecast(rowsLeft: Int?, pace: KnittingPace?) =
        ProjectStatistics(pace = pace, rowsLeft = rowsLeft?.let(RowCount::create)).timeLeft
}
