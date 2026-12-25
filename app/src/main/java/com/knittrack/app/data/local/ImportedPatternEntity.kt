package com.knittrack.app.data.local

import com.knittrack.app.data.local.entity.PatternEntity

/**
 * Схема из бэкапа.
 *
 * @property entity строка для записи в `patterns`.
 * @property hasBackupUuid uuid пришёл из бэкапа (1.4), а не сгенерирован при чтении.
 */
data class ImportedPatternEntity(
    val entity: PatternEntity,
    val hasBackupUuid: Boolean
)
