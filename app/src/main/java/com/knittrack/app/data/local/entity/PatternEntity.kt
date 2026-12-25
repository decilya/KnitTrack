package com.knittrack.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Room-сущность схемы вязания.
 *
 * @property uuid устойчивый ключ схемы: не меняется при переименовании и обновлении.
 */
@Entity(tableName = "patterns", indices = [Index(value = ["uuid"], unique = true)])
data class PatternEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val technique: String,
    val direction: String,
    @ColumnInfo(name = "is_reversible") val isReversible: Boolean,
    @ColumnInfo(name = "background_image_uri") val backgroundImageUri: String? = null,
    @ColumnInfo(name = "image_offset_x") val imageOffsetX: Float = 0f,
    @ColumnInfo(name = "image_offset_y") val imageOffsetY: Float = 0f,
    @ColumnInfo(name = "image_scale") val imageScale: Float = 1f,
    @ColumnInfo(name = "uuid", defaultValue = "''") val uuid: String = UUID.randomUUID().toString()
)
