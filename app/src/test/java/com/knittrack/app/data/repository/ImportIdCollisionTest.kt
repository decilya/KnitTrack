package com.knittrack.app.data.repository

import com.knittrack.app.domain.entity.ProjectUuid
import com.knittrack.app.domain.entity.PatternUuid
import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.KnittingProgress
import com.knittrack.app.domain.entity.RecordMetadata
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.data.local.AppDatabase
import com.knittrack.app.data.local.DatabaseCallback
import com.knittrack.app.data.mapper.toDomain
import com.knittrack.app.data.mapper.toEntity
import com.knittrack.app.data.parser.GsonBackupParser
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRepeat
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.StitchCount
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import com.knittrack.app.domain.entity.Technique
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/**
 * Импорт бэкапа с другого устройства: коллизии `patterns.id` и
 * `pattern_rows.id` с локальными данными (remap id, вариант A).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ImportIdCollisionTest {

    /**
     * В бэкапе схема «Схема» (id=1, ряд id=10), локально под теми же id лежит
     * другая схема «Чужая». Локальная схема остаётся нетронутой, схема из
     * бэкапа получает новые id, а все ссылки на неё (ряд, раппорт, операция,
     * проект) переписываются.
     */
    @Test
    fun importWithIdCollision_remapsBackupPatternAndKeepsLocalOne() = runTest(UnconfinedTestDispatcher()) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = openDb(context)
        val dest = openDb(context)
        try {
            seed(source, patternName = "Схема")
            seed(dest, patternName = "Чужая", withProject = false)
            val bytes = ByteArrayOutputStream()
            assertTrue(exporter(source).exportTo(bytes) is Result.Success)

            val result = importer(dest).importFrom(ByteArrayInputStream(bytes.toByteArray()))

            assertTrue("Expected Success, got $result", result is Result.Success)
            val patterns = dest.patternDao().getAllPatterns().associateBy { it.name }
            assertEquals(setOf("Чужая", "Схема"), patterns.keys)
            val local = patterns.getValue("Чужая")
            val imported = patterns.getValue("Схема")
            assertEquals(1L, local.id)
            assertNotEquals(1L, imported.id)

            val rowsByPattern = dest.patternDao().getAllRows().associateBy { it.patternId }
            assertEquals(10L, rowsByPattern.getValue(local.id).id)
            val importedRow = rowsByPattern.getValue(imported.id)
            assertNotEquals(10L, importedRow.id)

            val operationsByRow = dest.patternDao().getAllOperations().associateBy { it.patternRowId }
            assertEquals(setOf(10L, importedRow.id), operationsByRow.keys)
            assertEquals(
                setOf(local.id, imported.id),
                dest.patternRepeatDao().getAllRepeats().map { it.patternId }.toSet()
            )

            val project = dest.projectDao().getAllProjects().single().toDomain()
            assertEquals(imported.id, project.progress.patternId?.value)
            assertEquals(importedRow.id, project.progress.currentPatternRowId?.value)
        } finally {
            source.close()
            dest.close()
        }
    }

    /**
     * Повторный импорт того же бэкапа на том же устройстве не создаёт
     * дубликатов: коллизия «своя же схема» обновляется по PK.
     */
    @Test
    fun importSameBackupTwice_doesNotDuplicatePatterns() = runTest(UnconfinedTestDispatcher()) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dest = openDb(context)
        try {
            seed(dest, patternName = "Схема")
            val bytes = ByteArrayOutputStream()
            assertTrue(exporter(dest).exportTo(bytes) is Result.Success)

            assertTrue(importer(dest).importFrom(ByteArrayInputStream(bytes.toByteArray())) is Result.Success)

            assertEquals(1, dest.patternDao().getAllPatterns().size)
            assertEquals(1, dest.patternDao().getAllRows().size)
        } finally {
            dest.close()
        }
    }

    /**
     * Ряд из бэкапа (id=10, №1) занимает позицию, которую локально уже держит
     * другой ряд той же схемы (id=11, №1) — UNIQUE `(pattern_id, row_number)`.
     * Импорт откатывается целиком и возвращает типизированный
     * [ErrorCode.IMPORT_ROW_CONFLICT], а не общий `DatabaseError`.
     */
    @Test
    fun importWithRowPositionConflict_returnsImportConflictAndRollsBack() = runTest(UnconfinedTestDispatcher()) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = openDb(context)
        val dest = openDb(context)
        try {
            seed(source, patternName = "Схема")
            seed(dest, patternName = "Схема", withProject = false, rowId = 11L)

            val result = importer(dest).importFrom(asVersion13(export(source)))

            val error = (result as Result.Error).error
            assertTrue("Expected ValidationError, got $error", error is AppError.ValidationError)
            assertEquals(ErrorCode.IMPORT_ROW_CONFLICT, error.code)
            assertEquals(listOf(11L), dest.patternDao().getAllRows().map { it.id })
        } finally {
            source.close()
            dest.close()
        }
    }

    /** Переименованная локально схема узнаётся по uuid и не дублируется. */
    @Test
    fun importRenamedPatternWithSameUuid_updatesInsteadOfDuplicating() = withTwoDbs { source, dest ->
        seed(source, patternName = "Старое имя", uuid = "u-1")
        seed(dest, patternName = "Новое имя", uuid = "u-1", withProject = false)

        assertImported(importer(dest).importFrom(export(source)))

        assertEquals(listOf("Старое имя"), dest.patternDao().getAllPatterns().map { it.name })
    }

    /** Одинаковые id и имя не склеивают разные схемы. */
    @Test
    fun importSameNameWithOtherUuid_keepsBothPatterns() = withTwoDbs { source, dest ->
        seed(source, patternName = "Схема", uuid = "u-1")
        seed(dest, patternName = "Схема", uuid = "u-2", withProject = false)

        assertImported(importer(dest).importFrom(export(source)))

        assertEquals(setOf("u-1", "u-2"), dest.patternDao().getAllPatterns().map { it.uuid }.toSet())
    }

    /** Ряды той же схемы с другими id сопоставляются по номеру; повторный импорт идемпотентен. */
    @Test
    fun importSameUuidWithOtherRowIds_isIdempotent() = withTwoDbs { source, dest ->
        seed(source, patternName = "Схема", uuid = "u-1")
        seed(dest, patternName = "Схема", uuid = "u-1", withProject = false, rowId = 11L)

        assertImported(importer(dest).importFrom(export(source)))
        assertImported(importer(dest).importFrom(export(source)))

        assertEquals(listOf(11L), dest.patternDao().getAllRows().map { it.id })
        val project = dest.projectDao().getAllProjects().single().toDomain()
        assertEquals(11L, project.progress.currentPatternRowId?.value)
    }

    /** Бэкап 1.3 по-прежнему сохраняет привязку проекта к схеме. */
    @Test
    fun importVersion13Backup_keepsPatternLink() = withTwoDbs { source, dest ->
        seed(source, patternName = "Схема")

        assertImported(importer(dest).importFrom(asVersion13(export(source))))

        val project = dest.projectDao().getAllProjects().single().toDomain()
        assertEquals(1L, project.progress.patternId?.value)
    }

    private fun withTwoDbs(body: suspend (AppDatabase, AppDatabase) -> Unit) = runTest(UnconfinedTestDispatcher()) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = openDb(context)
        val dest = openDb(context)
        try {
            body(source, dest)
        } finally {
            source.close()
            dest.close()
        }
    }

    private fun assertImported(result: Result<Unit>) = assertTrue("Expected Success, got $result", result is Result.Success)

    private suspend fun export(db: AppDatabase): ByteArrayInputStream {
        val bytes = ByteArrayOutputStream()
        assertImported(exporter(db).exportTo(bytes))
        return ByteArrayInputStream(bytes.toByteArray())
    }

    /** Превращает бэкап в формат 1.3: без uuid. */
    private fun asVersion13(backup: ByteArrayInputStream): ByteArrayInputStream {
        val json = JsonParser.parseReader(backup.reader()).asJsonObject
        json.addProperty("version", "1.3")
        listOf("patterns", "projects", "sessions").forEach { section ->
            json.getAsJsonArray(section).forEach { it.asJsonObject.remove("uuid") }
        }
        return ByteArrayInputStream(json.toString().toByteArray())
    }

    private fun openDb(context: Context): AppDatabase =
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(DatabaseCallback)
            .build()

    private fun exporter(db: AppDatabase) = DataExporterImpl(
        BackupRepositoryImpl(db, db.projectDao(), db.sessionDao(), UuidGenerator(), FakeTimeProvider()),
        GsonBackupParser(Gson()),
        FakeTimeProvider(wallClock = 1L),
        noBackupPreferences(),
        UnconfinedTestDispatcher()
    )

    private fun importer(db: AppDatabase) = DataImporterImpl(
        BackupRepositoryImpl(db, db.projectDao(), db.sessionDao(), UuidGenerator(), FakeTimeProvider()),
        GsonBackupParser(Gson()),
        noBackupPreferences(),
        UnconfinedTestDispatcher()
    )

    /** Схема id=1 с рядом id=[rowId] (по умолчанию 10), раппортом A, операцией K и (опционально) проектом на них. */
    private suspend fun seed(
        db: AppDatabase,
        patternName: String,
        withProject: Boolean = true,
        rowId: Long = 10L,
        uuid: String = UuidGenerator().next()
    ) {
        val symbol = Symbol(code = "K", displayName = "Лицевая", textGlyph = "V", category = SymbolCategory.STANDARD)
        db.symbolDao().upsertSymbols(listOf(symbol.toEntity()))
        val pattern = Pattern(
            id = PatternId.create(1L),
            name = PatternName.create(patternName),
            reading = PatternReading(
                technique = Technique.KNITTING,
                direction = PatternDirection.LTR,
                isReversible = false
            ),
            uuid = PatternUuid.create(uuid)
        )
        db.patternDao().insertPatternOrThrow(pattern.toEntity())
        val row = PatternRow(id = PatternRowId.create(rowId), rowNumber = RowNumber.create(1))
        db.patternDao().insertRowsOrThrow(listOf(row.toEntity(1L)))
        val repeat = PatternRepeat(code = "A", stitchCount = StitchCount.create(2), rowCount = RowCount.create(1))
        db.patternRepeatDao().upsertRepeats(listOf(repeat.toEntity(1L)))
        val operation = PatternOperation(
            patternRowId = PatternRowId.create(rowId),
            columnStart = ColumnStart.create(0),
            symbol = symbol,
            repeatCode = "A"
        )
        db.patternDao().upsertOperations(listOf(operation.toEntity()))
        if (withProject) db.projectDao().insertProject(linkedProject(rowId).toEntity())
    }

    private fun linkedProject(rowId: Long) = Project(
        id = ProjectId.create(1L),
        name = ProjectName.create("Проект"),
        category = Category.KNITTING,
        metadata = RecordMetadata(
            createdAt = 100L,
            updatedAt = 200L,
            syncStatus = SyncStatus.PENDING
        ),
        progress = KnittingProgress(
            patternId = PatternId.create(1L),
            currentRowNumber = RowCount.create(1),
            currentPatternRowId = PatternRowId.create(rowId)
        ),
        uuid = ProjectUuid.create(UuidGenerator().next())
    )
}
