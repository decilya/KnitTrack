package com.knittrack.app.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.gson.Gson
import com.knittrack.app.domain.entity.SessionUuid
import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.data.local.AppDatabase
import com.knittrack.app.data.local.DatabaseCallback
import com.knittrack.app.data.local.entity.ProjectEntity
import com.knittrack.app.data.parser.GsonBackupParser
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.KnittingProgress
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.RowRepeat
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.service.CorrectSessionService
import com.knittrack.app.domain.service.SessionCorrection
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/** Правка и удаление сессии вместе с итогами проекта на настоящей базе. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SessionHistoryRoomTest {

    private val db = Room
        .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .addCallback(DatabaseCallback)
        .build()
    private val repository = SessionRepositoryImpl(db.sessionDao(), FakeTimeProvider())
    private val projects = ProjectRepositoryImpl(db.projectDao(), FakeTimeProvider())
    private val correctSession = CorrectSessionService(repository, UnconfinedTestDispatcher())
    private val scarf = ProjectId.create(1L)

    /** В проекте забытая на ночь сессия и обычная. */
    @Before
    fun seed() = runTest(UnconfinedTestDispatcher()) {
        db.projectDao().insertProject(
            ProjectEntity(
                id = scarf.value, name = "Шарф", category = "KNITTING", createdAt = 5L, updatedAt = 0L,
                totalTimeSeconds = 0L, syncStatus = "PENDING", uuid = "project-1"
            )
        )
        add(start = 1_000L, seconds = 36_000L, rows = 10)
        add(start = 90_000_000L, seconds = 600L, rows = 4)
    }

    /** Закрывает базу. */
    @After
    fun close() = db.close()

    private suspend fun add(start: Long, seconds: Long, rows: Int) = repository.addSessionAtomically(
        Session(
            projectId = scarf, startTimestamp = start, endTimestamp = start + seconds * 1_000L,
            durationSeconds = Duration.create(seconds), rowCount = RowCount.create(rows), updatedAt = 0L,
            uuid = SessionUuid.create(UuidGenerator().next())
        )
    )

    private suspend fun sessions() = (repository.getSessionsByProjectId(scarf) as Result.Success).data

    private suspend fun totals() = db.projectDao().getAllProjects().single().project
        .let { it.totalTimeSeconds to it.totalRows }

    /** Правка меняет сессию и итоги на разницу, начало и ключ остаются. */
    @Test
    fun correctionChangesTotals() = runTest(UnconfinedTestDispatcher()) {
        val forgotten = sessions().last()

        val result = correctSession(SessionCorrection(forgotten, Duration.create(3_600L), RowCount.create(12)))

        assertEquals(Result.Success(Unit), result)
        assertEquals(4_200L to 16, totals())
        val corrected = sessions().last()
        assertEquals(forgotten.uuid, corrected.uuid)
        assertEquals(1_000L to 3_601_000L, corrected.startTimestamp to corrected.endTimestamp)
    }

    /** Удаление вычитает сессию из итогов; повторное ничего не портит. */
    @Test
    fun deletionChangesTotalsOnce() = runTest(UnconfinedTestDispatcher()) {
        val forgotten = sessions().last()

        repository.deleteSession(forgotten.id)
        val repeated = repository.deleteSession(forgotten.id)

        assertEquals(600L to 4, totals())
        assertEquals(1, sessions().size)
        assertEquals(Result.Error(AppError.NotFoundError(ErrorCode.SESSION_NOT_FOUND, "id=${forgotten.id.value}")), repeated)
    }

    /** Обнулить сессию правкой нельзя, и правка удалённой сессии её не воскрешает. */
    @Test
    fun wrongCorrectionsAreRejected() = runTest(UnconfinedTestDispatcher()) {
        val forgotten = sessions().last()

        val empty = correctSession(SessionCorrection(forgotten, Duration.ZERO, RowCount.ZERO))
        repository.deleteSession(forgotten.id)
        val late = correctSession(SessionCorrection(forgotten, Duration.create(60L), RowCount.ZERO))

        assertEquals(
            listOf(ErrorCode.EMPTY_SESSION, ErrorCode.SESSION_NOT_FOUND),
            listOf(empty, late).map { (it as Result.Error).error.code }
        )
        assertEquals(600L to 4, totals())
    }

    /** Сессию удалённого проекта записать некуда. */
    @Test
    fun sessionOfMissingProjectIsRejected() = runTest(UnconfinedTestDispatcher()) {
        projects.deleteProject(scarf)

        val outcome = add(start = 1_000L, seconds = 60L, rows = 1)

        assertEquals(Result.Error(AppError.NotFoundError(ErrorCode.PROJECT_NOT_FOUND, "id=1")), outcome)
        assertEquals(Result.Success(0), repository.countSessions())
    }

    /** Число рядов ставится поверх сессий: они целы, а новая прибавляется к нему. */
    @Test
    fun rowsAreSetOverSessions() = runTest(UnconfinedTestDispatcher()) {
        projects.setRows(scarf, RowCount.create(3), RowRepeat.create(6), KnittingProgress())
        add(start = 99_000_000L, seconds = 60L, rows = 2)

        assertEquals(36_660L to 5, totals())
        assertEquals(listOf(2, 4, 10), sessions().map { it.rowCount.value })
        assertEquals(RowRepeat.create(6), (projects.getProjectById(scarf) as Result.Success).data.totals.repeat)
    }

    /** Удалили сессию, ряды которой уже распустили: итог не уходит ниже нуля, и следующие ряды считаются верно. */
    @Test
    fun totalIsNeverNegative() = runTest(UnconfinedTestDispatcher()) {
        projects.setRows(scarf, RowCount.create(3), null, KnittingProgress())
        repository.deleteSession(sessions().last().id)
        assertEquals(600L to 0, totals())

        add(start = 99_000_000L, seconds = 60L, rows = 2)
        db.projectDao().recomputeTotalsFromSessions()

        assertEquals(660L to 2, totals())
    }

    /** Поправка и повтор переживают перенос на другой телефон, где итог считается заново. */
    @Test
    fun correctionSurvivesBackup() = runTest(UnconfinedTestDispatcher()) {
        projects.setRows(scarf, RowCount.create(47), RowRepeat.create(6), KnittingProgress())
        val copy = ByteArrayOutputStream()
        val backup = BackupRepositoryImpl(db, db.projectDao(), db.sessionDao(), UuidGenerator(), FakeTimeProvider())
        val dispatcher = UnconfinedTestDispatcher()
        DataExporterImpl(backup, GsonBackupParser(Gson()), FakeTimeProvider(), noBackupPreferences(), dispatcher)
            .exportTo(copy)
        db.projectDao().deleteProjectById(scarf.value)

        DataImporterImpl(backup, GsonBackupParser(Gson()), noBackupPreferences(), dispatcher)
            .importFrom(ByteArrayInputStream(copy.toByteArray()))

        val restored = db.projectDao().getAllProjects().single().project
        assertEquals(listOf(47, 33, 6), listOf(restored.totalRows, restored.rowCorrection, restored.repeatRows))
    }
}
