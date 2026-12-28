package com.knittrack.app.data.repository

import com.knittrack.app.domain.entity.SymbolCategory
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.AppError
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.data.local.AppDatabase
import com.knittrack.app.data.local.DatabaseCallback
import com.knittrack.app.data.local.entity.PatternEntity
import com.knittrack.app.data.local.entity.PatternOperationEntity
import com.knittrack.app.data.local.entity.PatternRowEntity
import com.knittrack.app.data.local.entity.ProjectEntity
import com.knittrack.app.data.local.entity.SessionEntity
import com.knittrack.app.data.local.entity.SymbolEntity
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.model.ProjectDetails
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Правка и удаление на настоящей базе: каскады, запреты и триггеры видны только здесь. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DeletionRoomTest {

    private val db = Room
        .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .addCallback(DatabaseCallback)
        .build()
    private val projects = ProjectRepositoryImpl(db.projectDao(), FakeTimeProvider())
    private val patterns =
        PatternRepositoryImpl(db, db.patternDao(), db.symbolDao(), db.patternRepeatDao(), FakeTimeProvider())

    /** Проект остановился на ряду схемы, где стоит собственный символ этой схемы. */
    @Before
    fun seed() = runTest(UnconfinedTestDispatcher()) {
        db.patternDao().insertPatternOrThrow(
            PatternEntity(id = PATTERN, name = "Рис", technique = "KNITTING", direction = "LTR", isReversible = false, uuid = "pattern-1")
        )
        db.patternDao().insertRowsOrThrow(listOf(PatternRowEntity(id = 10L, patternId = PATTERN, rowNumber = 1)))
        db.symbolDao().upsertSymbols(
            listOf(
                SymbolEntity(
                    code = "OWN", displayName = "Свой", category = "CUSTOM", ownerPatternId = PATTERN, textGlyph = "x"
                )
            )
        )
        db.patternDao().insertOperationOrThrow(
            PatternOperationEntity(patternRowId = 10L, columnStart = 1, symbolCode = "OWN")
        )
        db.projectDao().insertProject(
            ProjectEntity(
                id = PROJECT, name = "Шарф", category = "KNITTING", createdAt = 0L, updatedAt = 0L,
                totalTimeSeconds = 60L, totalRows = 40, targetRowCount = 90, patternId = PATTERN,
                currentPatternRowId = 10L, currentStitch = 3, syncStatus = "SYNCED", uuid = "project-2"
            )
        )
        db.sessionDao().insertSession(
            SessionEntity(
                projectId = PROJECT, startTimestamp = 0L, endTimestamp = 60_000L, durationSeconds = 60L, rowCount = 40,
                updatedAt = 0L, syncStatus = "PENDING", uuid = "session-3"
            )
        )
    }

    /** Закрывает базу. */
    @After
    fun close() = db.close()

    /** Вместе с проектом уходят его сессии. */
    @Test
    fun projectIsDeletedWithSessions() = runTest(UnconfinedTestDispatcher()) {
        assertEquals(Result.Success(Unit), projects.deleteProject(ProjectId.create(PROJECT)))

        assertEquals(0, db.sessionDao().getSessionsByProjectId(PROJECT).size)
    }

    /** Схема удаляется, даже если по ней вяжут и в ней свои символы; ряды проекта целы. */
    @Test
    fun patternIsDeletedAndProjectKeepsRows() = runTest(UnconfinedTestDispatcher()) {
        assertEquals(Result.Success(Unit), patterns.deletePattern(PatternId.create(PATTERN)))

        val project = (projects.getProjectById(ProjectId.create(PROJECT)) as Result.Success).data
        assertNull(project.progress.patternId)
        assertEquals(0, project.progress.currentStitch.value)
        assertEquals(40, project.totals.rows.value)
        assertEquals(0, db.patternDao().getRowCount(PATTERN))
        assertEquals("PENDING", db.projectDao().getProjectById(PROJECT)?.project?.syncStatus)
    }

    /** Удалили ряд, на котором стоял проект: прогресс сброшен, и проект снова ждёт синхронизации. */
    @Test
    fun deletedRowResetsProgress() = runTest(UnconfinedTestDispatcher()) {
        assertEquals(Result.Success(Unit), patterns.deleteRow(PatternRowId.create(10L)))

        val project = db.projectDao().getProjectById(PROJECT)?.project
        assertEquals(listOf(null, 0, "PENDING"), listOf(project?.currentPatternRowId, project?.currentStitch, project?.syncStatus))
    }

    /** Символ, который стоит на схеме, не удаляется; освободившийся — удаляется один раз. */
    @Test
    fun usedSymbolIsKept() = runTest(UnconfinedTestDispatcher()) {
        val pattern = PatternId.create(PATTERN)
        val inUse = Result.Error(AppError.ValidationError(ErrorCode.SYMBOL_IN_USE, "code=OWN"))
        assertEquals(inUse, patterns.deleteSymbol(pattern, "OWN"))

        patterns.deleteOperation(PatternRowId.create(10L), ColumnStart.create(1))

        assertEquals(Result.Success(Unit), patterns.deleteSymbol(pattern, "OWN"))
        val missing = Result.Error(AppError.NotFoundError(ErrorCode.SYMBOL_NOT_FOUND, "code=OWN"))
        assertEquals(missing, patterns.deleteSymbol(pattern, "OWN"))
    }

    /** Код символа один на все схемы: занятый не перезаписывается. */
    @Test
    fun takenSymbolCodeIsRejected() = runTest(UnconfinedTestDispatcher()) {
        val same = Symbol(code = "OWN", displayName = "Другой", textGlyph = "y", category = SymbolCategory.CUSTOM)

        val taken = Result.Error(AppError.ValidationError(ErrorCode.SYMBOL_ALREADY_EXISTS, "code=OWN"))
        assertEquals(taken, patterns.addSymbol(same))
    }

    /** Правка меняет только название, категорию и цель. */
    @Test
    fun editKeepsProgress() = runTest(UnconfinedTestDispatcher()) {
        val id = ProjectId.create(PROJECT)
        val before = (projects.getProjectById(id) as Result.Success).data

        projects.updateDetails(id, ProjectDetails(ProjectName.create("Шаль"), Category.CROCHET, targetRows = null))

        val after = (projects.getProjectById(id) as Result.Success).data
        assertEquals(ProjectName.create("Шаль"), after.name)
        assertEquals(Category.CROCHET, after.category)
        assertEquals(before.totals.copy(targetRows = null), after.totals)
        assertEquals(before.progress, after.progress)
        assertEquals(RowCount.create(40), after.totals.rows)
    }

    private companion object {
        const val PATTERN = 1L
        const val PROJECT = 5L
    }
}
