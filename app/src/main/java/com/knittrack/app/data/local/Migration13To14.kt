package com.knittrack.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Миграция 13→14: поправка к рядам проекта и повтор узора. Итоги не меняются: поправка ноль. */
val MIGRATION_13_14: Migration = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) = addRowColumns(db)
}

/** Колонки поправки и повтора: одинаковы после обновления и после новой установки. */
internal fun addRowColumns(db: SupportSQLiteDatabase) {
    db.execSQL("ALTER TABLE projects ADD COLUMN row_correction INTEGER NOT NULL DEFAULT 0")
    db.execSQL("ALTER TABLE projects ADD COLUMN repeat_rows INTEGER CHECK(repeat_rows BETWEEN 1 AND 1000)")
}
