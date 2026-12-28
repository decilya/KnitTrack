package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.KnittingProgress
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.ProjectTotals
import com.knittrack.app.domain.entity.RecordMetadata
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.RowRepeat
import com.knittrack.app.domain.entity.StitchCount
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.domain.repository.PatternRepository
import com.knittrack.app.domain.repository.ProjectRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Ручной ввод рядов: как число делится с идущей сессией и куда уходит схема. */
class SetProjectRowsUseCaseTest : BaseTest() {

    private val projects = mockk<ProjectRepository>()
    private val patterns = mockk<PatternRepository>()
    private val setRows = SetProjectRowsUseCase(projects, ChartProgressService(patterns), coroutineRule.testDispatcher)
    private val repeat = RowRepeat.create(6)
    private val start = KnittingProgress(PATTERN, PatternRowId.create(2L), RowCount.create(2), StitchCount.create(4))
    private val saved = mutableListOf<Pair<Int, KnittingProgress>>()

    /** Связано 20 рядов, схема из трёх рядов стоит на втором. */
    @Before
    fun prepareProject() {
        coEvery { projects.getProjectById(PROJECT) } returns Result.Success(project)
        coEvery { patterns.getPatternById(PATTERN) } returns Result.Success(chart)
        coEvery { projects.setRows(PROJECT, any(), repeat, any()) } answers {
            saved += secondArg<RowCount>().value to arg(3)
            Result.Success(Unit)
        }
    }

    private suspend fun set(total: Int, sessionRows: Int) =
        setRows(SetProjectRowsParams(PROJECT, RowCount.create(total), RowCount.create(sessionRows), repeat))

    /** Сессия сохраняет свои ряды, пока их не больше, чем связано всего. */
    @Test
    fun sessionYieldsOnlyWhenTotalIsSmaller() = runTest {
        val left = listOf(47, 5, 3, 0).map { total -> set(total, sessionRows = 5) }

        assertEquals(listOf(5, 5, 3, 0).map { Result.Success(RowCount.create(it)) }, left)
        assertEquals(listOf(42, 0, 0, 0), saved.map { it.first })
    }

    /** Схема уходит на разницу с прежним счётом вместе с сессией; без разницы остаётся на той же петле. */
    @Test
    fun chartMovesByDifferenceInSameWrite() = runTest {
        set(total = 26, sessionRows = 5)
        set(total = 25, sessionRows = 5)

        assertEquals(listOf(PatternRowId.create(3L), start.currentPatternRowId), saved.map { it.second.currentPatternRowId })
        assertEquals(listOf(StitchCount.ZERO, start.currentStitch), saved.map { it.second.currentStitch })
    }

    /** Схема не прочиталась — число рядов тоже не меняется. */
    @Test
    fun unreadableChartLeavesRowsAlone() = runTest {
        val failure = Result.Error(AppError.DatabaseError(IllegalStateException()))
        coEvery { patterns.getPatternById(PATTERN) } returns failure

        assertEquals(failure, set(total = 30, sessionRows = 0))
        coVerify(exactly = 0) { projects.setRows(any(), any(), any(), any()) }
    }

    private val project = Project(
        id = PROJECT,
        name = ProjectName.create("Шарф"),
        category = Category.KNITTING,
        metadata = RecordMetadata(createdAt = 0L, updatedAt = 0L, syncStatus = SyncStatus.PENDING),
        totals = ProjectTotals(rows = RowCount.create(20)),
        progress = start
    )

    private val chart = Pattern(
        id = PATTERN,
        name = PatternName.create("Рис"),
        reading = PatternReading(Technique.KNITTING, PatternDirection.ALTERNATING, isReversible = false),
        content = PatternContent(rows = (1..3).map { PatternRow(PatternRowId.create(it.toLong()), RowNumber.create(it)) })
    )

    private companion object {
        val PROJECT = ProjectId.create(1L)
        val PATTERN = PatternId.create(9L)
    }
}
