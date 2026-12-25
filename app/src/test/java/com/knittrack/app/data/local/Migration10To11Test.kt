package com.knittrack.app.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Миграция 10→11: удаление `project_progress`, `CHECK` на `pattern_repeats`,
 * защита триггера раппорта и `patterns.uuid`.
 */
@RunWith(RobolectricTestRunner::class)
class Migration10To11Test {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val dbName = "migration-10-11-test.db"
    private var room: AppDatabase? = null

    /** Удаляет базу, оставшуюся от прошлого прогона. */
    @Before
    fun setUp() {
        context.deleteDatabase(dbName)
    }

    /** Закрывает и удаляет базу теста. */
    @After
    fun tearDown() {
        room?.close()
        context.deleteDatabase(dbName)
    }

    /** Таблица без читателей удаляется. */
    @Test
    fun dropsProjectProgress() {
        val db = migrate()

        assertEquals(0, db.count("SELECT 1 FROM sqlite_master WHERE name = 'project_progress'"))
    }

    /** Каждая существующая схема получает свой UUID. */
    @Test
    fun assignsDistinctUuidToEveryPattern() {
        val db = migrate()

        val uuids = db.strings("SELECT uuid FROM patterns ORDER BY id")
        assertEquals(listOf(UUID_LENGTH, UUID_LENGTH), uuids.map { it.length })
        assertNotEquals(uuids[0], uuids[1])
    }

    /** Негодный раппорт удаляется вместе со ссылками на него, годный остаётся. */
    @Test
    fun removesInvalidRepeatsAndTheirReferences() {
        val db = migrate()

        assertEquals(listOf("A"), db.strings("SELECT code FROM pattern_repeats"))
        assertEquals(listOf("A", ""), db.strings("SELECT IFNULL(repeat_code, '') FROM pattern_operations ORDER BY column_start"))
        assertEquals(0, db.count("PRAGMA foreign_key_check"))
    }

    /** `CHECK` не пускает раппорт без петель или рядов. */
    @Test
    fun rejectsEmptyRepeat() {
        val db = migrate()

        assertThrows(Exception::class.java) { db.execSQL("INSERT INTO pattern_repeats VALUES (1, 'B', 0, 1)") }
        assertThrows(Exception::class.java) { db.execSQL("INSERT INTO pattern_repeats VALUES (1, 'C', 1, 0)") }
    }

    /** Переходы NULL → код и код → NULL проходят через триггер. */
    @Test
    fun repeatTriggerChecksTransitionsFromNull() {
        val db = migrate()
        val update = "UPDATE pattern_operations SET repeat_code = %s WHERE column_start = 1"

        assertThrows(Exception::class.java) { db.execSQL(update.format("'чужой'")) }
        db.execSQL(update.format("'A'"))
        db.execSQL(update.format("NULL"))
    }

    /** Свежая установка получает ту же схему: без `project_progress`, с `CHECK`. */
    @Test
    fun freshInstallHasSameGuards() {
        val opened = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addCallback(DatabaseCallback)
            .allowMainThreadQueries()
            .build()
        room = opened
        val db = opened.openHelper.writableDatabase
        db.execSQL(
            "INSERT INTO patterns (id, name, technique, direction, is_reversible, " +
                "image_offset_x, image_offset_y, image_scale, uuid) VALUES (1, 'P', 'KNITTING', 'LTR', 0, 0, 0, 1, 'u')"
        )

        assertEquals(0, db.count("SELECT 1 FROM sqlite_master WHERE name = 'project_progress'"))
        assertThrows(Exception::class.java) { db.execSQL("INSERT INTO pattern_repeats VALUES (1, 'B', 0, 1)") }
    }

    private fun migrate(): SupportSQLiteDatabase {
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        val legacy = SQLiteDatabase.openOrCreateDatabase(file, null)
        LegacySchemaHelper.createVersion(legacy, 10)
        seed(legacy)
        legacy.close()
        val opened = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(MIGRATION_10_11)
            .allowMainThreadQueries()
            .build()
        room = opened
        return opened.openHelper.writableDatabase
    }

    private fun seed(db: SQLiteDatabase) {
        val pattern = "INSERT INTO patterns (id, name, technique, direction, is_reversible, " +
            "image_offset_x, image_offset_y, image_scale) VALUES (%d, 'Схема', 'KNITTING', 'LTR', 0, 0.0, 0.0, 1.0)"
        db.execSQL(pattern.format(1))
        db.execSQL(pattern.format(2))
        db.execSQL("INSERT INTO pattern_rows (id, pattern_id, row_number) VALUES (10, 1, 1)")
        db.execSQL("INSERT INTO pattern_repeats VALUES (1, 'A', 4, 2), (1, 'BAD', 0, 2)")
        db.execSQL(
            "INSERT INTO pattern_operations (pattern_row_id, column_start, symbol_code, repeat_code) " +
                "VALUES (10, 0, 'K', 'A'), (10, 1, 'K', 'BAD')"
        )
    }

    private fun SupportSQLiteDatabase.count(sql: String): Int = query(sql).use { it.count }

    private fun SupportSQLiteDatabase.strings(sql: String): List<String> = query(sql).use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
    }

    private companion object {
        const val UUID_LENGTH = 36
    }
}
