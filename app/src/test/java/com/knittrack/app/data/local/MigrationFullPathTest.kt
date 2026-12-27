package com.knittrack.app.data.local

import org.junit.Assert.assertThrows
import android.database.sqlite.SQLiteConstraintException
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Полный путь миграций: база каждой поддерживаемой старой версии (5..11)
 * открывается Room с полным набором миграций, схема проходит валидацию Room,
 * а пользовательские данные сохраняются.
 */
@RunWith(RobolectricTestRunner::class)
class MigrationFullPathTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val dbName = "migration-full-path-test.db"

    /** Удаляет базу, оставшуюся от прошлого прогона. */
    @Before
    fun setUp() {
        context.deleteDatabase(dbName)
    }

    /** Удаляет созданную тестом базу. */
    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    /** v5 → v14. */
    @Test
    fun migratesFromV5() = assertDataSurvivesMigration(fromVersion = 5)

    /** v6 → v14. */
    @Test
    fun migratesFromV6() = assertDataSurvivesMigration(fromVersion = 6)

    /** v7 → v14. */
    @Test
    fun migratesFromV7() = assertDataSurvivesMigration(fromVersion = 7)

    /** v8 → v14. */
    @Test
    fun migratesFromV8() = assertDataSurvivesMigration(fromVersion = 8)

    /** v9 → v14. */
    @Test
    fun migratesFromV9() = assertDataSurvivesMigration(fromVersion = 9)

    /** v10 → v14. */
    @Test
    fun migratesFromV10() = assertDataSurvivesMigration(fromVersion = 10)

    /** v11 → v14. */
    @Test
    fun migratesFromV11() = assertDataSurvivesMigration(fromVersion = 11)

    private fun assertDataSurvivesMigration(fromVersion: Int) = runBlocking {
        createLegacyDatabase(fromVersion)

        val room = openWithAllMigrations()
        val db = room.openHelper.writableDatabase

        assertEquals(CURRENT_VERSION, db.version)
        db.query(
            "SELECT p.name, p.total_rows, p.current_stitch, r.row_number, s.row_count " +
                "FROM projects p " +
                "INNER JOIN pattern_rows r ON r.id = p.current_pattern_row_id " +
                "INNER JOIN sessions s ON s.project_id = p.id"
        ).use { cursor ->
            assertEquals(1, cursor.count)
            cursor.moveToFirst()
            assertEquals("Свитер", cursor.getString(0))
            assertEquals(12, cursor.getInt(1))
            assertEquals(3, cursor.getInt(2))
            assertEquals(2, cursor.getInt(3))
            assertEquals(12, cursor.getInt(4))
        }
        db.execSQL("INSERT INTO craft_cards (project_id, swatch_side, stretch_percent, stitch_multiple) VALUES (1, 10, 7, 4)")
        assertThrows(SQLiteConstraintException::class.java) {
            db.execSQL("UPDATE craft_cards SET stitch_multiple = 0")
        }
        assertThrows(SQLiteConstraintException::class.java) {
            db.execSQL("UPDATE projects SET repeat_rows = 0")
        }
        db.query("PRAGMA foreign_key_check").use { assertEquals(0, it.count) }
        room.close()
    }

    private fun createLegacyDatabase(version: Int) {
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        LegacySchemaHelper.createVersion(db, version)
        seed(db)
        db.close()
    }

    private fun seed(db: SQLiteDatabase) {
        db.execSQL(
            "INSERT INTO patterns (id, name, technique, direction, is_reversible, " +
                "image_offset_x, image_offset_y, image_scale) VALUES " +
                "(1, 'Схема', 'KNITTING', 'LTR', 0, 0.0, 0.0, 1.0)"
        )
        db.execSQL("INSERT INTO pattern_rows (id, pattern_id, row_number) VALUES (10, 1, 2)")
        val rowNumberColumn = if (db.version < 10) "current_row_number, " else ""
        val rowNumberValue = if (db.version < 10) "2, " else ""
        db.execSQL(
            "INSERT INTO projects (id, name, category, created_at, updated_at, total_time_seconds, " +
                "total_rows, pattern_id, ${rowNumberColumn}current_pattern_row_id, current_stitch, " +
                "sync_status) VALUES (1, 'Свитер', 'KNITTING', 0, 0, 60, 12, 1, ${rowNumberValue}10, 3, 'PENDING')"
        )
        db.execSQL(
            "INSERT INTO sessions (project_id, start_time, end_time, duration_seconds, row_count, " +
                "updated_at, sync_status) VALUES (1, 0, 60, 60, 12, 0, 'PENDING')"
        )
    }

    private fun openWithAllMigrations(): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabaseMigrations.MIGRATION_5_6,
                AppDatabaseMigrations.MIGRATION_6_7,
                AppDatabaseMigrations.MIGRATION_7_8,
                AppDatabaseMigrations.MIGRATION_8_9,
                AppDatabaseMigrations.MIGRATION_9_10,
                MIGRATION_10_11,
                MIGRATION_11_12,
                MIGRATION_12_13, MIGRATION_13_14
            )
            .allowMainThreadQueries()
            .build()

    private companion object {
        const val CURRENT_VERSION = 14
    }
}
