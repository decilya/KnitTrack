package com.knittrack.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import androidx.room.Relation

/** Карточка вещи; удаляется вместе с проектом. */
@Entity(
    tableName = "craft_cards",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class CraftCardEntity(
    @PrimaryKey
    @ColumnInfo(name = "project_id")
    val projectId: Long,
    val recipient: String?,
    val size: String?,
    val remarks: String?,
    val material: String?,
    val thickness: String?,
    val colors: String?,
    val tool: String?,
    @ColumnInfo(name = "swatch_side")
    val swatchSide: Double,
    @ColumnInfo(name = "stitches_before")
    val stitchesBefore: Double?,
    @ColumnInfo(name = "rows_before")
    val rowsBefore: Double?,
    @ColumnInfo(name = "stitches_after")
    val stitchesAfter: Double?,
    @ColumnInfo(name = "rows_after")
    val rowsAfter: Double?,
    @ColumnInfo(name = "stretch_percent")
    val stretchPercent: Double,
    @ColumnInfo(name = "stitch_multiple")
    val stitchMultiple: Int,
    val heel: String?
)

/** Мерка карточки; [position] хранит порядок, в котором их записали. */
@Entity(
    tableName = "card_measurements",
    primaryKeys = ["project_id", "position"],
    foreignKeys = [
        ForeignKey(
            entity = CraftCardEntity::class,
            parentColumns = ["project_id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class CardMeasurementEntity(
    @ColumnInfo(name = "project_id")
    val projectId: Long,
    val position: Int,
    val name: String,
    val axis: String,
    val centimeters: Double?
)

/** Карточка со всеми мерками. */
data class CraftCardWithMeasurements(
    @Embedded
    val card: CraftCardEntity,
    @Relation(parentColumn = "project_id", entityColumn = "project_id")
    val measurements: List<CardMeasurementEntity>
)
