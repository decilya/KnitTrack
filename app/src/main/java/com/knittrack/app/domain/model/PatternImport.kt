package com.knittrack.app.domain.model

/**
 * Итог сохранения схем из бэкапа.
 *
 * @property remappedIds id из бэкапа → локальный id, только для изменившихся.
 * @property matchedByUuid локальные id схем, узнанных по uuid: их ряды
 *   сопоставляются по номеру.
 * @property replacedIds локальные id всех узнанных схем: их содержимое заменяется содержимым копии.
 */
data class PatternImport(
    val remappedIds: Map<Long, Long> = emptyMap(),
    val matchedByUuid: Set<Long> = emptySet(),
    val replacedIds: Set<Long> = emptySet()
)
