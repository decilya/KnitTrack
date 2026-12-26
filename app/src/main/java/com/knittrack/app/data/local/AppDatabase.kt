package com.knittrack.app.data.local

import com.knittrack.app.data.local.entity.CardMeasurementEntity
import com.knittrack.app.data.local.entity.CraftCardEntity
import androidx.room.Database
import androidx.room.RoomDatabase
import com.knittrack.app.data.local.entity.ProjectEntity
import com.knittrack.app.data.local.entity.SessionEntity
import com.knittrack.app.data.local.entity.PatternEntity
import com.knittrack.app.data.local.entity.PatternRowEntity
import com.knittrack.app.data.local.entity.SymbolEntity
import com.knittrack.app.data.local.entity.PatternOperationEntity
import com.knittrack.app.data.local.entity.PatternRepeatEntity

/**
 * Главная конфигурация базы данных приложения Room.
 *
 * ВАЖНО:
 * 1. Все классы, аннотированные @Entity, перечислены в `entities`.
 * 2. Текущая версия схемы: 13 (см. `version = 13`).
 * 3. Каждая миграция должна вручную переносить CHECK constraints
 *    в новую CREATE TABLE — Room их не видит и не сохраняет.
 *    См. docs/architecture/vo-pattern.md.
 */
@Database(
    entities = [
        ProjectEntity::class,
        SessionEntity::class,
        PatternEntity::class,
        PatternRowEntity::class,
        SymbolEntity::class,
        PatternOperationEntity::class,
        PatternRepeatEntity::class,
        CraftCardEntity::class,
        CardMeasurementEntity::class
    ],
    version = 13,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    /** Доступ к проектам. */
    abstract fun projectDao(): ProjectDao
    /** Доступ к сессиям. */
    abstract fun sessionDao(): SessionDao
    /** Доступ к схемам, рядам и операциям. */
    abstract fun patternDao(): PatternDao
    /** Доступ к символам легенды. */
    abstract fun symbolDao(): SymbolDao
    /** Доступ к раппортам. */
    abstract fun patternRepeatDao(): PatternRepeatDao
    /** Доступ к карточкам вещей. */
    abstract fun craftCardDao(): CraftCardDao
}
