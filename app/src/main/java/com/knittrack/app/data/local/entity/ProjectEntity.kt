package com.knittrack.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Room-сущность проекта.
 * 
 * ВАЖНО: Kotlin-поля названы в camelCase (по стилю Kotlin),
 * но физические имена колонок в БД — snake_case.
 * Это реализуется через аннотацию @ColumnInfo(name = "...").
 *
 * @property totalRows сумма рядов сессий и [rowCorrection]; не бывает меньше нуля.
 * @property uuid устойчивый ключ проекта: одинаков на всех устройствах.
 */
@Entity(
    tableName = "projects",
    foreignKeys = [
        ForeignKey(entity = PatternEntity::class, parentColumns = ["id"], childColumns = ["pattern_id"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = PatternRowEntity::class, parentColumns = ["id"], childColumns = ["current_pattern_row_id"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [
        Index(value = ["pattern_id"]),
        Index(value = ["current_pattern_row_id"]),
        Index(value = ["uuid"], unique = true)
    ]
)
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    
    val name: String,
    
    val category: String,
    
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    
    @ColumnInfo(name = "total_time_seconds")
    val totalTimeSeconds: Long,
    
    @ColumnInfo(name = "total_rows", defaultValue = "0")
    val totalRows: Int = 0,

    @ColumnInfo(name = "target_row_count")
    val targetRowCount: Int? = null,

    @ColumnInfo(name = "pattern_id")
    val patternId: Long? = null,

    @ColumnInfo(name = "current_pattern_row_id")
    val currentPatternRowId: Long? = null,

    @ColumnInfo(name = "current_stitch", defaultValue = "0")
    val currentStitch: Int = 0,

    @ColumnInfo(name = "sync_status")
    val syncStatus: String,

    @ColumnInfo(name = "uuid", defaultValue = "''")
    val uuid: String = UUID.randomUUID().toString(),

    @ColumnInfo(name = "row_correction", defaultValue = "0")
    val rowCorrection: Int = 0,

    @ColumnInfo(name = "repeat_rows")
    val repeatRows: Int? = null
)
