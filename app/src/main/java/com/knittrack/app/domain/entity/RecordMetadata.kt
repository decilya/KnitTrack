package com.knittrack.app.domain.entity

import com.knittrack.app.core.common.SyncStatus

/**
 * Служебные метки записи для хранения и синхронизации.
 *
 * @property createdAt Время создания, мс.
 * @property updatedAt Время последнего изменения, мс.
 * @property syncStatus Статус синхронизации.
 */
data class RecordMetadata(
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: SyncStatus
)
