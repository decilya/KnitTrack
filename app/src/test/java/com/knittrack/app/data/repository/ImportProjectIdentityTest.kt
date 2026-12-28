package com.knittrack.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.gson.Gson
import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.data.local.AppDatabase
import com.knittrack.app.data.local.DatabaseCallback
import com.knittrack.app.data.local.entity.ProjectEntity
import com.knittrack.app.data.local.entity.SessionEntity
import com.knittrack.app.data.parser.GsonBackupParser
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream

/** Импорт узнаёт проекты и сессии по uuid и не перезаписывает чужие записи с тем же числовым id. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ImportProjectIdentityTest {

    private lateinit var db: AppDatabase

    /** Пустая база в памяти. */
    @Before
    fun setUp() {
        db = openDb()
    }

    /** Закрывает базу. */
    @After
    fun tearDown() = db.close()

    /** Проект с другого телефона добавляется рядом с локальным, время каждого остаётся своим. */
    @Test
    fun foreignRecordsWithSameIdsAreAdded() = runTest {
        saveLocal(projectId = 1L, sessionId = 1L, durationSeconds = 600L)

        assertEquals(Result.Success(Unit), import(backup(name = "Чужой")))

        assertEquals(
            mapOf("Шарф" to 600L, "Чужой" to 100L),
            db.projectDao().getAllProjects().associate { it.project.name to it.project.totalTimeSeconds }
        )
    }

    /** Тот же uuid под другим id — та же запись: обновляется, id остаётся локальным. */
    @Test
    fun sameUuidUpdatesLocalRecords() = runTest {
        saveLocal(projectId = 5L, sessionId = 7L, projectUuid = "p", sessionUuid = "s")

        import(backup(name = "Новое имя"))
        import(backup(name = "Новое имя"))

        val project = db.projectDao().getAllProjects().single().project
        assertEquals(5L to "Новое имя", project.id to project.name)
        val session = db.sessionDao().getAllSessions().single()
        assertEquals(7L to 5L, session.id to session.projectId)
    }

    /** В бэкапе до 1.4 uuid нет: свой проект узнаётся по времени создания и имени. */
    @Test
    fun backupWithoutUuidMatchesByCreation() = runTest {
        saveLocal(projectId = 5L, sessionId = 7L, projectUuid = "p", sessionUuid = "s")
        val oldBackup = backup(name = "Шарф", version = "1.3", projectUuid = null, sessionUuid = null)

        import(oldBackup)
        import(oldBackup)

        assertEquals(listOf("p"), db.projectDao().getAllProjects().map { it.project.uuid })
        assertEquals(listOf("s"), db.sessionDao().getAllSessions().map { it.uuid })
    }

    /** Сессия без проекта в бэкапе не приписывается локальному проекту с тем же id. */
    @Test
    fun sessionOfMissingProjectRollsBackImport() = runTest {
        saveLocal(projectId = 9L, sessionId = 7L)

        val outcome = import(backup(name = "Чужой", sessionProjectId = 9L))

        assertEquals(ErrorCode.INVALID_BACKUP_OPERATIONS, (outcome as Result.Error).error.code)
        assertEquals(listOf("Шарф"), db.projectDao().getAllProjects().map { it.project.name })
        assertEquals(listOf(7L), db.sessionDao().getAllSessions().map { it.id })
    }

    /** Экспорт пишет uuid, импорт в пустую базу их сохраняет. */
    @Test
    fun exportCarriesUuids() = runTest {
        saveLocal(projectId = 5L, sessionId = 7L, projectUuid = "p", sessionUuid = "s")
        val file = ByteArrayOutputStream()
        DataExporterImpl(
            backupRepository(), GsonBackupParser(Gson()), FakeTimeProvider(), noBackupPreferences(), UnconfinedTestDispatcher()
        ).exportTo(file)
        db.close()
        db = openDb()

        import(file.toString("UTF-8"))

        assertEquals("p", db.projectDao().getAllProjects().single().project.uuid)
        assertEquals("s", db.sessionDao().getAllSessions().single().uuid)
    }

    private fun openDb(): AppDatabase =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(DatabaseCallback)
            .build()

    private fun backupRepository() = BackupRepositoryImpl(db, db.projectDao(), db.sessionDao(), UuidGenerator(), FakeTimeProvider())

    private suspend fun import(json: String): Result<Unit> = DataImporterImpl(
        backupRepository(), GsonBackupParser(Gson()), noBackupPreferences(), UnconfinedTestDispatcher()
    ).importFrom(json.byteInputStream())

    private suspend fun saveLocal(
        projectId: Long,
        sessionId: Long,
        durationSeconds: Long = 60L,
        projectUuid: String = "local-project",
        sessionUuid: String = "local-session"
    ) {
        db.projectDao().insertProject(
            ProjectEntity(
                id = projectId, name = "Шарф", category = "KNITTING", createdAt = CREATED_AT, updatedAt = 0L,
                totalTimeSeconds = durationSeconds, syncStatus = "PENDING", uuid = projectUuid
            )
        )
        db.sessionDao().insertSession(
            SessionEntity(
                id = sessionId, projectId = projectId, startTimestamp = STARTED_AT, endTimestamp = 0L,
                durationSeconds = durationSeconds, rowCount = 1, updatedAt = 0L, syncStatus = "PENDING", uuid = sessionUuid
            )
        )
    }

    private fun backup(
        name: String,
        version: String = "1.4",
        projectUuid: String? = "p",
        sessionUuid: String? = "s",
        sessionProjectId: Long = 1L
    ): String = """
        {
          "version": "$version", "exportDate": 1,
          "projects": [{
            "id": 1, "name": "$name", "category": "KNITTING", "createdAt": $CREATED_AT,
            "updatedAt": 1, "syncStatus": "PENDING" ${uuidField(projectUuid)}
          }],
          "sessions": [{
            "id": 1, "projectId": $sessionProjectId, "startTimestamp": $STARTED_AT, "endTimestamp": 1, "durationSeconds": 100,
            "rowCount": 1, "updatedAt": 1, "syncStatus": "PENDING" ${uuidField(sessionUuid)}
          }]
        }
    """

    private fun uuidField(uuid: String?): String = if (uuid == null) "" else ", \"uuid\": \"$uuid\""

    private companion object {
        const val CREATED_AT = 1_000L
        const val STARTED_AT = 2_000L
    }
}
