package com.knittrack.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** `pattern_repeats` с `CHECK`: раппорт без петель или рядов невозможен. */
internal const val CREATE_PATTERN_REPEATS_V11 =
    "CREATE TABLE pattern_repeats (pattern_id INTEGER NOT NULL, code TEXT NOT NULL, " +
        "stitch_count INTEGER NOT NULL CHECK(stitch_count > 0), " +
        "row_count INTEGER NOT NULL CHECK(row_count > 0), " +
        "PRIMARY KEY(pattern_id, code), " +
        "FOREIGN KEY(pattern_id) REFERENCES patterns(id) ON DELETE CASCADE)"

/**
 * Миграция 10→11: удаляет `project_progress`, добавляет uuid схемам, проектам, сессиям
 * и `CHECK` на `pattern_repeats`, пересоздаёт триггеры раппорта.
 */
val MIGRATION_10_11: Migration = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS project_progress")
        listOf("patterns", "projects", "sessions").forEach { addUuidColumn(db, it) }
        rebuildPatternRepeats(db)
    }
}

/** Случайный UUID версии 4 средствами SQLite: своё значение для каждой строки одним запросом. */
private const val RANDOM_UUID_SQL =
    "lower(hex(randomblob(4)) || '-' || hex(randomblob(2)) || '-4' || substr(hex(randomblob(2)), 2) || '-' || " +
        "substr('89AB', abs(random() % 4) + 1, 1) || substr(hex(randomblob(2)), 2) || '-' || hex(randomblob(6)))"

/** Добавляет таблице [table] уникальный `uuid` и заполняет его у существующих строк. */
internal fun addUuidColumn(db: SupportSQLiteDatabase, table: String) {
    db.execSQL("ALTER TABLE $table ADD COLUMN uuid TEXT NOT NULL DEFAULT ''")
    db.execSQL("UPDATE $table SET uuid = $RANDOM_UUID_SQL")
    db.execSQL("CREATE UNIQUE INDEX index_${table}_uuid ON $table (uuid)")
}

/**
 * SQLite не добавляет `CHECK` через `ALTER`: таблица пересоздаётся.
 * Триггеры ссылаются на неё, поэтому на время пересоздания снимаются.
 * `repeat_code` не внешний ключ — ссылки на негодные раппорты обнуляются явно.
 */
private fun rebuildPatternRepeats(db: SupportSQLiteDatabase) {
    db.execSQL("DROP TRIGGER IF EXISTS trg_repeat_code_check_insert")
    db.execSQL("DROP TRIGGER IF EXISTS trg_repeat_code_check_update")
    db.execSQL(
        "UPDATE pattern_operations SET repeat_code = NULL " +
            "WHERE repeat_code IS NOT NULL AND NOT EXISTS (" +
            "SELECT 1 FROM pattern_repeats pr " +
            "INNER JOIN pattern_rows r ON r.pattern_id = pr.pattern_id " +
            "WHERE r.id = pattern_operations.pattern_row_id " +
            "AND pr.code = pattern_operations.repeat_code " +
            "AND pr.stitch_count > 0 AND pr.row_count > 0)"
    )
    db.execSQL("ALTER TABLE pattern_repeats RENAME TO pattern_repeats_old")
    db.execSQL(CREATE_PATTERN_REPEATS_V11)
    db.execSQL(
        "INSERT INTO pattern_repeats SELECT pattern_id, code, stitch_count, row_count " +
            "FROM pattern_repeats_old WHERE stitch_count > 0 AND row_count > 0"
    )
    db.execSQL("DROP TABLE pattern_repeats_old")
    db.execSQL(AppDatabaseMigrations.CREATE_TRIGGER_REPEAT_INSERT_V9)
    db.execSQL(AppDatabaseMigrations.CREATE_TRIGGER_REPEAT_UPDATE_V9)
}
