package com.knittrack.app.data.local.entity

import androidx.room.ColumnInfo
import com.knittrack.app.core.common.SyncStatus

/** Столбцы projects, которые меняет правка проекта; остальные Room не трогает. */
data class ProjectDetailsUpdate(
    val id: Long,
    val name: String,
    val category: String,
    @ColumnInfo(name = "target_row_count")
    val targetRowCount: Int?,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "sync_status")
    val syncStatus: String = SyncStatus.PENDING.name
)
