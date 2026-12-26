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

    /** Повреждённый JSON даёт ошибку ввода-вывода. */
    @Test
    fun importFromReturnsIoErrorOnInvalidJSON() = runTest(UnconfinedTestDispatcher()) {
        coEvery { backupRepository.withTransaction<Unit>(any()) } coAnswers {
            val block = firstArg<suspend () -> Unit>()
            block()
        }

        val invalidJson = "not a json"
        val inputStream = ByteArrayInputStream(invalidJson.toByteArray(Charsets.UTF_8))
        val result = importer.importFrom(inputStream)

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.IoError)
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
