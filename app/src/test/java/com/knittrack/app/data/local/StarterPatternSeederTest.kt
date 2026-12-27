package com.knittrack.app.data.local

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.gson.Gson
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.R
import com.knittrack.app.data.parser.GsonBackupParser
import com.knittrack.app.data.di.DatabaseModule
import com.knittrack.app.data.repository.BackupRepositoryImpl
import com.knittrack.app.data.repository.DataExporterImpl
import com.knittrack.app.data.repository.DataImporterImpl
import com.knittrack.app.data.repository.PatternRepositoryImpl
import com.knittrack.app.data.repository.noBackupPreferences
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternId
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Готовые схемы в базе: установка, обновление, занятый код символа и копия с другого устройства. */
// Приложение пустое: настоящее в фоне меняет язык, и названия схем зависели бы от гонки.
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class StarterPatternSeederTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val dbName = "knittrack_database"

    /** Удаляет базу, оставшуюся от прошлого запуска. */
    @Before
    fun setUp() {
        context.deleteDatabase(dbName)
    }

    /** Удаляет тестовую базу. */
    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    /** Сразу после установки каждая готовая схема открывается со всеми рядами и петлями. */
    @Test
    fun freshInstallOpensEveryStarterPattern() = runBlocking {
        val db = DatabaseModule.provideAppDatabase(context)
        try {
            val expected = STARTER_PATTERNS.associate { pattern ->
                context.getString(pattern.nameRes) to pattern.rows.map { row -> row.map { it.code to it.colorHex } }
            }

            assertEquals(expected, loadPatterns(db).associate { it.name.value to it.stitches() })
        } finally {
            db.close()
        }
    }

    /** Обновление добавляет готовые схемы и не трогает свою. */
    @Test
    fun upgradeKeepsOwnPattern() = runBlocking {
        createV11 { }
        val db = openMigrated()
        try {
            val names = db.patternDao().getAllPatterns().map { it.name }

            assertEquals(STARTER_PATTERNS.size + 1, names.size)
            assertEquals("Моя", names.first())
        } finally {
            db.close()
        }
    }

    /** Свой символ с кодом C6F остаётся у пользователя; пропадает только схема, которой он нужен. */
    @Test
    fun takenSymbolCodeSkipsOnlyItsPattern() = runBlocking {
        createV11 { db ->
            db.execSQL(
                "INSERT INTO symbols (code, owner_pattern_id, display_name, text_glyph, category, " +
                    "default_column_span, default_row_span) VALUES ('C6F', 1, 'Мой', 'c', 'CUSTOM', 1, 1)"
            )
        }
        val db = openMigrated()
        try {
            val expected = STARTER_PATTERNS.filter { it.nameRes != R.string.starter_cable }.map { "Готовая ${it.nameRes}" }

            assertEquals(listOf("Моя") + expected, loadPatterns(db).map { it.name.value })
            assertEquals("Мой", db.symbolDao().getAllSymbols().single { it.code == "C6F" }.displayName)
        } finally {
            db.close()
        }
    }

    /** Копия с другого телефона не удваивает готовые схемы, даже если id там другие. */
    @Test
    fun backupFromAnotherDeviceDoesNotDuplicate() = runBlocking {
        createV11 { }
        val source = openMigrated()
        val dest = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(DatabaseCallback)
            .addCallback(testStarterPatterns)
            .build()
        try {
            val bytes = ByteArrayOutputStream()
            assertTrue(exporter(source).exportTo(bytes) is Result.Success)

            val imported = importer(dest).importFrom(ByteArrayInputStream(bytes.toByteArray()))

            assertTrue("получено $imported", imported is Result.Success)
            assertEquals(loadPatterns(source).summary(), loadPatterns(dest).summary())
        } finally {
            source.close()
            dest.close()
        }
    }

    private fun createV11(customize: (SQLiteDatabase) -> Unit) {
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            LegacySchemaHelper.createVersion(db, 11)
            db.execSQL(
                "INSERT INTO patterns (id, name, technique, direction, is_reversible, image_offset_x, " +
                    "image_offset_y, image_scale, uuid) VALUES (1, 'Моя', 'KNITTING', 'LTR', 0, 0, 0, 1, 'mine')"
            )
            customize(db)
        }
    }

    private fun openMigrated(): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, dbName).addMigrations(MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14).build()

    private suspend fun loadPatterns(db: AppDatabase): List<Pattern> {
        val repository = PatternRepositoryImpl(db, db.patternDao(), db.symbolDao(), db.patternRepeatDao(), FakeTimeProvider())
        return db.patternDao().getAllPatterns().map { entity ->
            when (val loaded = repository.getPatternById(PatternId.create(entity.id))) {
                is Result.Success -> loaded.data
                is Result.Error -> throw AssertionError("${entity.name}: ${loaded.error}", loaded.error.cause)
            }
        }
    }

    private fun Pattern.stitches() = content.rows.map { row -> row.operations.map { it.symbol.code to it.colorHex } }

    private fun List<Pattern>.summary() = associate { it.name.value to it.stitches() } to size

    private fun exporter(db: AppDatabase) = DataExporterImpl(
        BackupRepositoryImpl(db, db.projectDao(), db.sessionDao()),
        GsonBackupParser(Gson()),
        FakeTimeProvider(wallClock = 1L),
        noBackupPreferences(),
        Dispatchers.IO
    )

    private fun importer(db: AppDatabase) = DataImporterImpl(
        BackupRepositoryImpl(db, db.projectDao(), db.sessionDao()),
        GsonBackupParser(Gson()),
        noBackupPreferences(),
        Dispatchers.IO
    )
}
