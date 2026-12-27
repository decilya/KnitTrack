package com.knittrack.app.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Какие данные база не примет, даже если ошибётся код. */
@RunWith(RobolectricTestRunner::class)
class DatabaseCallbackTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val opened = mutableListOf<AppDatabase>()
    private val db: SupportSQLiteDatabase by lazy { open { addCallback(DatabaseCallback) }.also(::seed) }

    /** Закрывает базы: они живут в памяти. */
    @After
    fun tearDown() = opened.forEach { it.close() }

    /** Таблицы, созданные вручную, совпадают с сущностями: иначе Room не найдёт колонку или индекс. */
    @Test
    fun handWrittenTablesMatchEntities() {
        val byRoom = open { }

        CHECKED_TABLES.keys.forEach { table ->
            SHAPE_QUERIES.forEach { query ->
                assertEquals("$table: $query", byRoom.rows(query.format(table)), db.rows(query.format(table)))
            }
        }
    }

    /** Значения вне границ предметной области не записываются. */
    @Test
    fun rejectsValuesOutOfRange() {
        listOf(
            "UPDATE projects SET name = '  '",
            "UPDATE projects SET name = '${"я".repeat(101)}'",
            "UPDATE projects SET total_time_seconds = -1",
            "UPDATE projects SET total_rows = -1",
            "UPDATE projects SET repeat_rows = 0",
            "UPDATE sessions SET duration_seconds = -1",
            "UPDATE pattern_repeats SET stitch_count = 0",
            "UPDATE pattern_repeats SET row_count = 0",
            "UPDATE craft_cards SET swatch_side = 0",
            "UPDATE craft_cards SET rows_after = 1001",
            "UPDATE craft_cards SET stretch_percent = 51",
            "UPDATE craft_cards SET stitch_multiple = 0",
            "UPDATE card_measurements SET centimeters = 0"
        ).forEach(::assertRejected)
    }

    /** Прогресс стоит только на ряде своей схемы, а петли без ряда не бывает. */
    @Test
    fun progressStaysInsideProjectPattern() {
        assertRejected("UPDATE projects SET current_pattern_row_id = 20")
        assertRejected("UPDATE projects SET current_pattern_row_id = NULL")
        assertRejected(insertProject(uuid = "p2", patternId = 1, rowId = 20, stitch = 0))
        assertRejected(insertProject(uuid = "p2", patternId = null, rowId = null, stitch = 5))
    }

    /** Операция ссылается только на раппорт своей схемы; без раппорта её тоже можно записать. */
    @Test
    fun repeatBelongsToOperationPattern() {
        assertRejected("UPDATE pattern_operations SET repeat_code = 'B' WHERE column_start = 0")
        assertRejected("UPDATE pattern_operations SET repeat_code = 'B' WHERE column_start = 1")
        assertRejected("INSERT INTO pattern_operations (pattern_row_id, column_start, symbol_code, repeat_code) VALUES (10, 2, 'K', 'B')")

        db.execSQL("UPDATE pattern_operations SET repeat_code = NULL WHERE column_start = 0")
        db.execSQL("UPDATE pattern_operations SET repeat_code = 'A' WHERE column_start = 1")
    }

    /** Двух записей с одним uuid не бывает: по нему их сопоставляет импорт. */
    @Test
    fun uuidIsUnique() {
        assertRejected("UPDATE patterns SET uuid = 'pattern-1'")
        assertRejected(insertProject(uuid = "project-1", patternId = null, rowId = null, stitch = 0))
        assertRejected("INSERT INTO sessions $SESSION_COLUMNS VALUES (1, 0, 60, 60, 1, 0, 'PENDING', 'session-1')")
    }

    /** Косая черта в значках доходит до базы одной чертой. */
    @Test
    fun symbolGlyphsAreNotEscaped() {
        assertEquals(
            listOf(listOf("2\\2"), listOf("3\\3"), listOf("\\")),
            db.rows("SELECT text_glyph FROM symbols WHERE code IN ('C4F', 'C6F', 'SSK') ORDER BY code")
        )
    }

    private fun open(configure: RoomDatabase.Builder<AppDatabase>.() -> Unit): SupportSQLiteDatabase =
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .apply(configure)
            .build()
            .also(opened::add)
            .openHelper.writableDatabase

    /** Две схемы и проект на пятой петле первой из них. Всё это база принимает. */
    private fun seed(db: SupportSQLiteDatabase) {
        listOf(1, 2).forEach { id ->
            db.execSQL(
                "INSERT INTO patterns (id, name, technique, direction, is_reversible, image_offset_x, " +
                    "image_offset_y, image_scale, uuid) VALUES ($id, 'С', 'KNITTING', 'LTR', 0, 0, 0, 1, 'pattern-$id')"
            )
            db.execSQL("INSERT INTO pattern_rows (id, pattern_id, row_number) VALUES (${id * 10}, $id, 1)")
        }
        db.execSQL("INSERT INTO pattern_repeats VALUES (1, 'A', 4, 2), (2, 'B', 4, 2)")
        db.execSQL(
            "INSERT INTO pattern_operations (pattern_row_id, column_start, symbol_code, repeat_code) " +
                "VALUES (10, 0, 'K', 'A'), (10, 1, 'K', NULL)"
        )
        db.execSQL(insertProject(uuid = "project-1", patternId = 1, rowId = 10, stitch = 5))
        db.execSQL("INSERT INTO sessions $SESSION_COLUMNS VALUES (1, 0, 60, 60, 1, 0, 'PENDING', 'session-1')")
        db.execSQL("INSERT INTO craft_cards (project_id, swatch_side, stretch_percent, stitch_multiple) VALUES (1, 10, 7, 4)")
        db.execSQL("INSERT INTO card_measurements VALUES (1, 0, 'Обхват', 'WIDTH', 90)")
    }

    private fun insertProject(uuid: String, patternId: Int?, rowId: Int?, stitch: Int) =
        "INSERT INTO projects (name, category, created_at, updated_at, total_time_seconds, sync_status, " +
            "pattern_id, current_pattern_row_id, current_stitch, uuid) " +
            "VALUES ('Свитер', 'KNITTING', 0, 0, 0, 'PENDING', $patternId, $rowId, $stitch, '$uuid')"

    private fun assertRejected(sql: String) {
        assertThrows(sql, SQLiteConstraintException::class.java) { db.execSQL(sql) }
    }

    private fun SupportSQLiteDatabase.rows(sql: String): List<List<String?>> = query(sql).use { cursor ->
        buildList {
            while (cursor.moveToNext()) add(List(cursor.columnCount) { cursor.getString(it) })
        }
    }

    private companion object {
        const val SESSION_COLUMNS =
            "(project_id, start_time, end_time, duration_seconds, row_count, updated_at, sync_status, uuid)"

        /** Колонки, внешние ключи и индексы таблицы — всё, что Room сверяет с сущностью. */
        val SHAPE_QUERIES = listOf(
            "SELECT name, type, \"notnull\", dflt_value, pk FROM pragma_table_info('%s') ORDER BY name",
            "SELECT \"table\", \"from\", \"to\", on_update, on_delete FROM pragma_foreign_key_list('%s') ORDER BY \"from\"",
            "SELECT i.name, i.\"unique\", c.name FROM pragma_index_list('%s') i " +
                "JOIN pragma_index_info(i.name) c ORDER BY i.name, c.seqno"
        )
    }
}
