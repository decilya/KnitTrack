package com.knittrack.app.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.data.local.AppDatabase
import com.knittrack.app.data.local.DatabaseCallback
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.PatternUuid
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.domain.service.AddProjectParams
import com.knittrack.app.domain.service.AddProjectService
import com.knittrack.app.domain.service.AttachPatternParams
import com.knittrack.app.domain.service.AttachPatternService
import com.knittrack.app.domain.service.ChartProgressService
import com.knittrack.app.domain.service.MoveChartRowParams
import com.knittrack.app.domain.service.MoveChartRowUseCase
import com.knittrack.app.domain.service.SetProjectRowsParams
import com.knittrack.app.domain.service.SetProjectRowsUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Главный путь вязальщицы на настоящей базе: создала схему, привязала, считает ряды. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AttachedPatternPathTest {

    /** После привязки схема идёт за счётчиком и за введённым числом рядов, а за последним рядом начинается снова. */
    @Test
    fun createdPatternIsAttachedAndFollowed() = runTest(UnconfinedTestDispatcher()) {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(DatabaseCallback)
            .build()
        try {
            val dispatcher = UnconfinedTestDispatcher(testScheduler)
            val patterns = PatternRepositoryImpl(db, db.patternDao(), db.symbolDao(), db.patternRepeatDao(), FakeTimeProvider())
            val projects = ProjectRepositoryImpl(db.projectDao(), FakeTimeProvider())
            val moveChartRow = MoveChartRowUseCase(projects, ChartProgressService(patterns), dispatcher)

            val patternId = patterns.addPattern(emptyPattern(), RowCount.create(2)).value()
            val projectId = AddProjectService(projects, dispatcher, FakeTimeProvider(), UuidGenerator())
                .invoke(AddProjectParams("Шарф", Category.KNITTING)).value()
            AttachPatternService(projects, dispatcher).invoke(AttachPatternParams(projectId, patternId)).value()

            var knitted = 0
            val chartRows = listOf(1, 1, 1, -1, -1, -1).map { delta ->
                knitted += delta
                moveChartRow(MoveChartRowParams(projectId, delta, RowCount.create(knitted))).value()
                projects.getProjectById(projectId).value().progress.currentRowNumber.value
            }

            assertEquals(listOf(1, 2, 1, 2, 1, 0), chartRows)

            val setRows = SetProjectRowsUseCase(projects, ChartProgressService(patterns), dispatcher)
            setRows(SetProjectRowsParams(projectId, RowCount.create(4), sessionRows = RowCount.ZERO, repeat = null)).value()
            val project = projects.getProjectById(projectId).value()
            assertEquals(4 to 2, project.totals.rows.value to project.progress.currentRowNumber.value)
        } finally {
            db.close()
        }
    }

    private fun emptyPattern() = Pattern(
        id = PatternId.ZERO,
        name = PatternName.create("Рис"),
        reading = PatternReading(Technique.KNITTING, PatternDirection.ALTERNATING, isReversible = false),
        uuid = PatternUuid.create("pattern-1")
    )

    private fun <T> Result<T>.value(): T = when (this) {
        is Result.Success -> data
        is Result.Error -> throw AssertionError("ожидался успех, получено $error", error.cause)
    }
}
