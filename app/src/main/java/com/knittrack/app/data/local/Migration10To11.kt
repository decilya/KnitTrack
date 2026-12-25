package com.knittrack.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.UUID

/** `pattern_repeats` с `CHECK`: раппорт без петель или рядов невозможен. */
internal const val CREATE_PATTERN_REPEATS_V11 =
    "CREATE TABLE pattern_repeats (pattern_id INTEGER NOT NULL, code TEXT NOT NULL, " +
        "stitch_count INTEGER NOT NULL CHECK(stitch_count > 0), " +
        "row_count INTEGER NOT NULL CHECK(row_count > 0), " +
        "PRIMARY KEY(pattern_id, code), " +
        "FOREIGN KEY(pattern_id) REFERENCES patterns(id) ON DELETE CASCADE)"

/**
 * Миграция 10→11: удаляет `project_progress`, добавляет `patterns.uuid`
 * и `CHECK` на `pattern_repeats`, пересоздаёт триггеры раппорта.
 */
val MIGRATION_10_11: Migration = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS project_progress")
        addPatternUuid(db)
        rebuildPatternRepeats(db)
    }
}

private fun addPatternUuid(db: SupportSQLiteDatabase) {
    db.execSQL("ALTER TABLE patterns ADD COLUMN uuid TEXT NOT NULL DEFAULT ''")
    db.query("SELECT id FROM patterns").use { cursor ->
        while (cursor.moveToNext()) {
            db.execSQL(
                "UPDATE patterns SET uuid = ? WHERE id = ?",
                arrayOf<Any>(UUID.randomUUID().toString(), cursor.getLong(0))
            )
        }
    }
    db.execSQL("CREATE UNIQUE INDEX index_patterns_uuid ON patterns (uuid)")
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
