package com.knittrack.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Готовые схемы с названиями без ресурсов. */
internal val testStarterPatterns = StarterPatternSeeder { "Готовая $it" }

/** Миграция 11→12 для тестов, которые открывают старую базу. */
internal val MIGRATION_11_12 = Migration11To12(testStarterPatterns)

/** Тест более раннего шага считает строки в таблицах: готовые схемы ему мешают, а схема БД в v12 та же. */
internal val EMPTY_MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) = Unit
}
