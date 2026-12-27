package com.knittrack.app.data.local

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/** При установке дополняет базу тем, чего Room не описывает: `CHECK`, триггерами и символами легенды. */
internal object DatabaseCallback : RoomDatabase.Callback() {

    override fun onCreate(db: SupportSQLiteDatabase) {
        CHECKED_TABLES.keys.reversed().forEach { db.execSQL("DROP TABLE $it") }
        CHECKED_TABLES.values.forEach { db.execSQL(it) }
        CHECKED_TABLE_INDICES.forEach { db.execSQL(it) }
        INTEGRITY_TRIGGERS.forEach { db.execSQL(it) }
        db.execSQL(SYSTEM_SYMBOLS_INSERT)
    }
}
