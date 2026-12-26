package com.knittrack.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Величина карточки: null или в тех же границах, что в Domain. */
private fun amount(column: String, nullable: Boolean = true): String =
    "$column REAL${if (nullable) "" else " NOT NULL"} CHECK($column BETWEEN 0.1 AND 1000)"

/** Миграция 12→13: карточка вещи и её мерки. Прежние таблицы не меняются. */
val MIGRATION_12_13: Migration = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE craft_cards (project_id INTEGER NOT NULL, " +
                "recipient TEXT, size TEXT, remarks TEXT, material TEXT, thickness TEXT, colors TEXT, tool TEXT, " +
                "${amount("swatch_side", nullable = false)}, " +
                "${amount("stitches_before")}, ${amount("rows_before")}, " +
                "${amount("stitches_after")}, ${amount("rows_after")}, " +
                "stretch_percent REAL NOT NULL CHECK(stretch_percent BETWEEN -50 AND 50), " +
                "stitch_multiple INTEGER NOT NULL CHECK(stitch_multiple BETWEEN 1 AND 100), " +
                "heel TEXT, PRIMARY KEY(project_id), " +
                "FOREIGN KEY(project_id) REFERENCES projects(id) ON DELETE CASCADE)"
        )
        db.execSQL(
            "CREATE TABLE card_measurements (project_id INTEGER NOT NULL, position INTEGER NOT NULL, " +
                "name TEXT NOT NULL, axis TEXT NOT NULL, ${amount("centimeters")}, " +
                "PRIMARY KEY(project_id, position), " +
                "FOREIGN KEY(project_id) REFERENCES craft_cards(project_id) ON DELETE CASCADE)"
        )
    }
}
