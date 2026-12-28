package com.knittrack.app.data.repository

import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.core.common.AppError
import com.knittrack.app.domain.entity.PatternId
import org.junit.Assert.assertNull
import com.knittrack.app.domain.entity.StitchCount
import com.knittrack.app.data.local.DatabaseCallback

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.data.local.AppDatabase
import com.knittrack.app.data.local.entity.PatternEntity
import com.knittrack.app.data.local.entity.PatternRowEntity
import com.knittrack.app.data.local.entity.ProjectEntity
import com.knittrack.app.domain.entity.ProjectId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Round-trip 3NF-проекции: `current_row_number` derived из `pattern_rows.row_number`
 * через LEFT JOIN (P2, v10).
 *
 * `UnconfinedTestDispatcher`: без `advanceUntilIdle`, операции БД синхронные
 * (`allowMainThreadQueries`).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ProjectRepositoryImplRoomTest {

    private fun openDb(context: Context): AppDatabase =
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(DatabaseCallback)
            .build()

    private suspend fun seedPatternWithRows(db: AppDatabase) {
        db.patternDao().insertPatternOrThrow(
            PatternEntity(
                id = 1L,
                name = "Схема",
                technique = "KNITTING",
                direction = "LTR",
                isReversible = false,
                uuid = "pattern-1"
            )
        )
        db.patternDao().insertRowsOrThrow(
            listOf(
                PatternRowEntity(id = 10L, patternId = 1L, rowNumber = 5),
                PatternRowEntity(id = 11L, patternId = 1L, rowNumber = 7)
            )
        )
    }

    private fun projectEntity(
        id: Long = 0L,
        patternId: Long? = 1L,
        currentPatternRowId: Long? = 10L,
        currentStitch: Int = 0
    ): ProjectEntity = ProjectEntity(
        id = id,
        name = "P$id",
        category = "KNITTING",
        createdAt = 0L,
        updatedAt = 0L,
        totalTimeSeconds = 0L,
        patternId = patternId,
        currentPatternRowId = currentPatternRowId,
        currentStitch = currentStitch,
        syncStatus = "PENDING",
        uuid = UuidGenerator().next()
    )

    /**
     * getProjectById: currentPatternRowId = 10, у которого row_number = 5,
     * derived currentRowNumber = 5 (через LEFT JOIN).
     */
    @Test
    fun getProjectById_derivesCurrentRowNumberFromJoin() = runTest(UnconfinedTestDispatcher()) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = openDb(context)
        try {
            seedPatternWithRows(db)
            val newId = db.projectDao().insertProject(projectEntity(currentPatternRowId = 10L))
            val repository = ProjectRepositoryImpl(db.projectDao(), FakeTimeProvider())

            val result = repository.getProjectById(ProjectId.create(newId))

            assertTrue("expected Success, got $result", result is Result.Success)
            val project = (result as Result.Success).data
            assertEquals(10L, project.progress.currentPatternRowId?.value)
            assertEquals(5, project.progress.currentRowNumber.value)
        } finally {
            db.close()
        }
    }

    /**
     * getProjectById: currentPatternRowId = null → derived currentRowNumber = 0.
     */
    @Test
    fun getProjectById_nullRowId_returnsZero() = runTest(UnconfinedTestDispatcher()) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = openDb(context)
        try {
            seedPatternWithRows(db)
            val newId = db.projectDao().insertProject(projectEntity(currentPatternRowId = null))
            val repository = ProjectRepositoryImpl(db.projectDao(), FakeTimeProvider())

            val result = repository.getProjectById(ProjectId.create(newId))

            assertTrue(result is Result.Success)
            val project = (result as Result.Success).data
            assertEquals(null, project.progress.currentPatternRowId)
            assertEquals(0, project.progress.currentRowNumber.value)
        } finally {
            db.close()
        }
    }

    /**
     * getAllProjectsFlow: 2 проекта (с row и без) — каждый получает свой derived номер.
     */
    @Test
    fun getAllProjectsFlow_joinDerivesForEach() = runTest(UnconfinedTestDispatcher()) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = openDb(context)
        try {
            seedPatternWithRows(db)
            val id1 = db.projectDao().insertProject(projectEntity(currentPatternRowId = 10L))
            val id2 = db.projectDao().insertProject(projectEntity(currentPatternRowId = 11L))
            val id3 = db.projectDao().insertProject(projectEntity(currentPatternRowId = null))
            val repository = ProjectRepositoryImpl(db.projectDao(), FakeTimeProvider())

            val projects = repository.getAllProjectsFlow().first()

            assertEquals(3, projects.size)
            assertEquals(5, projects.first { it.id.value == id1 }.progress.currentRowNumber.value)
            assertEquals(7, projects.first { it.id.value == id2 }.progress.currentRowNumber.value)
            assertEquals(0, projects.first { it.id.value == id3 }.progress.currentRowNumber.value)
        } finally {
            db.close()
        }
    }

    /**
     * Ключ к D&D: при изменении `pattern_rows.row_number` Flow
     * `getAllProjectsFlow` переизлучается (Room инвалидирует JOIN-запрос).
     *
     * `runBlocking` (не `runTest`): Room invalidation tracker работает в
     * реальных потоках ArchTaskExecutor, виртуальное время `runTest` его не
     * двигает. `delay(100)` — время на подписку коллектора.
     */
    @Test
    fun getAllProjectsFlow_reemitsOnPatternRowUpdate(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = openDb(context)
        try {
            seedPatternWithRows(db)
            val id = db.projectDao().insertProject(projectEntity(currentPatternRowId = 10L))
            val repository = ProjectRepositoryImpl(db.projectDao(), FakeTimeProvider())

            // Детерминированно: Channel вместо async+delay. Гарантированно получаем
            // initial emission (5) через receive, затем после update — второй (9).
            val received = Channel<Int>(Channel.UNLIMITED)

            val collector = launch {
                repository.getAllProjectsFlow()
                    .map { list -> list.firstOrNull { it.id.value == id }?.progress?.currentRowNumber?.value }
                    .filterNotNull()
                    .collect { received.send(it) }
            }

            val first = withTimeoutOrNull(5_000L) { received.receive() }
            assertEquals(5, first)

            db.patternDao().updateRowNumber(10L, 9)

            val second = withTimeoutOrNull(5_000L) { received.receive() }
            assertEquals(9, second)

            collector.cancel()
            received.close()
        } finally {
            db.close()
        }
    }

    /** updateProjectProgress с rowId = null сбрасывает позицию по схеме. */
    @Test
    fun updateProjectProgress_nullRowId_resetsPosition() = runTest(UnconfinedTestDispatcher()) {
        val db = openDb(ApplicationProvider.getApplicationContext<Context>())
        try {
            seedPatternWithRows(db)
            val id = ProjectId.create(db.projectDao().insertProject(projectEntity(currentPatternRowId = 10L)))
            val repository = ProjectRepositoryImpl(db.projectDao(), FakeTimeProvider())

            val update = repository.updateProjectProgress(id, null, StitchCount.ZERO)

            assertTrue("expected Success, got $update", update is Result.Success)
            val project = (repository.getProjectById(id) as Result.Success).data
            assertNull(project.progress.currentPatternRowId)
            assertEquals(0, project.progress.currentRowNumber.value)
        } finally {
            db.close()
        }
    }

    /** Смена и отвязка схемы сбрасывают ряд и петлю схемы, но не счётчик рядов проекта. */
    @Test
    fun attachPattern_restartsPatternButKeepsTotals() = runTest(UnconfinedTestDispatcher()) {
        val db = openDb(ApplicationProvider.getApplicationContext())
        try {
            seedPatternWithRows(db)
            val other = db.patternDao().insertPatternOrThrow(
                PatternEntity(name = "Рис", technique = "KNITTING", direction = "LTR", isReversible = false, uuid = "pattern-3")
            )
            val id = ProjectId.create(db.projectDao().insertProject(projectEntity(currentStitch = 3).copy(totalRows = 40)))
            val repository = ProjectRepositoryImpl(db.projectDao(), FakeTimeProvider())

            for (chosen in listOf(PatternId.create(other), null)) {
                assertEquals(Result.Success(Unit), repository.attachPattern(id, chosen))

                val project = (repository.getProjectById(id) as Result.Success).data
                assertEquals(chosen, project.progress.patternId)
                assertNull(project.progress.currentPatternRowId)
                assertEquals(StitchCount.ZERO, project.progress.currentStitch)
                assertEquals(40, project.totals.rows.value)
            }
        } finally {
            db.close()
        }
    }

    /** Схему нельзя привязать к проекту, которого нет. */
    @Test
    fun attachPattern_missingProject_returnsNotFound() = runTest(UnconfinedTestDispatcher()) {
        val db = openDb(ApplicationProvider.getApplicationContext())
        try {
            val result = ProjectRepositoryImpl(db.projectDao(), FakeTimeProvider()).attachPattern(ProjectId.create(99L), null)

            assertTrue("получено $result", (result as Result.Error).error is AppError.NotFoundError)
        } finally {
            db.close()
        }
    }
}
