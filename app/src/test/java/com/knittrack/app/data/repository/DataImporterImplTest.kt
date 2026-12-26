package com.knittrack.app.data.repository

import com.knittrack.app.core.common.ErrorCode
import com.google.gson.GsonBuilder
import com.knittrack.app.data.parser.GsonBackupParser
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.repository.BackupRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.ByteArrayInputStream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Assert.assertEquals
import java.io.InputStream
import java.io.IOException
import android.database.SQLException
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Импорт данных из JSON. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DataImporterImplTest {

    private val backupRepository = mockk<BackupRepository>(relaxed = true)
    private val gson = GsonBuilder().create()
    private val importer = DataImporterImpl(backupRepository, GsonBackupParser(gson), noBackupPreferences(), UnconfinedTestDispatcher())

    private val testJson = """
        {
          "version": "1.0",
          "exportDate": 123456789,
          "projects": [
            {
              "id": 1, "name": "Project A", "category": "KNITTING",
              "createdAt": 100, "totalTimeSeconds": 500,
              "patternId": 7, "currentPatternRowId": 9, "currentRowNumber": 4,
              "updatedAt": 200, "syncStatus": "PENDING"
            }
          ],
          "sessions": [
            {
              "id": 1, "projectId": 1, "startTimestamp": 100,
              "endTimestamp": 200, "durationSeconds": 100,
              "rowCount": 10, "updatedAt": 200, "syncStatus": "PENDING"
            }
          ]
        }
    """.trimIndent()

    /** Корректный бэкап разбирается и записывается через DAO. */
    @Test
    fun importFromSuccessfullyParsesJSONAndInsertsIntoDAOs() = runTest(UnconfinedTestDispatcher()) {
        coEvery { backupRepository.withTransaction<Unit>(any()) } coAnswers {
            val block = firstArg<suspend () -> Unit>()
            block()
        }

        coEvery { backupRepository.saveProjectsBatch(any()) } returns mapOf(1L to 1L)

        val inputStream = ByteArrayInputStream(testJson.toByteArray(Charsets.UTF_8))
        val result = importer.importFrom(inputStream)

        assertTrue(result is Result.Success)
        coVerify {
            backupRepository.saveProjectsBatch(
                match {
                    it.size == 1 &&
                        it[0].name.value == "Project A" &&
                        it[0].progress.patternId == null &&
                        it[0].progress.currentPatternRowId == null &&
                        it[0].progress.currentRowNumber.value == 0
                }
            )
        }
        coVerify { backupRepository.saveSessionsBatch(match { it.size == 1 && it[0].rowCount == RowCount.create(10) }) }
    }

    /** Не бэкап, оборванный файл и записи без обязательных полей — ошибка файла, а не базы или диска. */
    @Test
    fun brokenFileIsReportedAsInvalidBackup() = runTest(UnconfinedTestDispatcher()) {
        coEvery { backupRepository.withTransaction<Unit>(any()) } coAnswers { firstArg<suspend () -> Unit>()() }
        val brokenFiles = listOf(
            "not a json",
            "",
            "{}",
            """{"projects": []}""",
            """{"version": "1.4", "projects": [""",
            """{"version": "1.4", "projects": [{"id": "abc"}]}""",
            """{"version": "1.4", "projects": [{"id": 1}]}""",
            """{"version": "1.4", "patternRows": [{"id": 1, "patternId": 1, "rowNumber": 0}]}"""
        )

        brokenFiles.forEach { json ->
            assertEquals(
                json,
                ErrorCode.INVALID_BACKUP_OPERATIONS,
                (importer.importFrom(json.byteInputStream()) as Result.Error).error.code
            )
        }
    }

    /** Сбой чтения файла и сбой базы не выдаются за испорченный бэкап. */
    @Test
    fun deviceFailuresKeepTheirCodes() = runTest(UnconfinedTestDispatcher()) {
        coEvery { backupRepository.withTransaction<Unit>(any()) } coAnswers { firstArg<suspend () -> Unit>()() }
        val unreadable = object : InputStream() {
            override fun read(): Int = throw IOException("нет доступа")
        }
        assertEquals(ErrorCode.IO_ERROR, (importer.importFrom(unreadable) as Result.Error).error.code)

        coEvery { backupRepository.recomputeProjectTotals() } throws SQLException("диск заполнен")
        val valid = """{"version": "1.4"}""".byteInputStream()
        assertEquals(ErrorCode.DATABASE_ERROR, (importer.importFrom(valid) as Result.Error).error.code)
    }

    /** `"settings": null` — настроек в файле нет, остальное импортируется. */
    @Test
    fun nullSettingsAreSkipped() = runTest(UnconfinedTestDispatcher()) {
        coEvery { backupRepository.withTransaction<Unit>(any()) } coAnswers { firstArg<suspend () -> Unit>()() }

        assertEquals(
            Result.Success(Unit),
            importer.importFrom("""{"version": "1.4", "settings": null}""".byteInputStream())
        )
    }

    /**
     * P2 (LIN/BIZ): Проверяет, что при импорте бэкапа с битым repeatCode
     * (orphan) возвращается ValidationError, а не DatabaseError.
     */
    @Test
    fun importFrom_returnsValidationError_onOrphanRepeatCode() = runTest {
        val backupRepo = mockk<BackupRepository>(relaxed = true)
        
        coEvery { backupRepo.savePatternOperationsBatch(any()) } returns
            Result.Error(AppError.ValidationError(ErrorCode.INVALID_BACKUP_OPERATIONS))
        coEvery { backupRepo.withTransaction<Unit>(any()) } coAnswers {
            firstArg<suspend () -> Unit>()()
        }

        val importer = DataImporterImpl(backupRepo, GsonBackupParser(GsonBuilder().create()), noBackupPreferences(), UnconfinedTestDispatcher())
        
        val json = """
            {
              "version": "1.2",
              "patternOperations": [
                { "patternRowId": 1, "columnStart": 0, "symbolCode": "K", "repeatCode": "ORPHAN" }
              ]
            }
        """.trimIndent()

        val result = importer.importFrom(json.byteInputStream())
        
        assertTrue(result is Result.Error)
        val error = (result as Result.Error).error
        assertTrue("Expected ValidationError, got ${error::class.simpleName}: $error", error is AppError.ValidationError)
        assertTrue(error.code == ErrorCode.INVALID_BACKUP_OPERATIONS)
    }
}
