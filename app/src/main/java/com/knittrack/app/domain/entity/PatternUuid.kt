package com.knittrack.app.domain.entity

/**
 * Устойчивый идентификатор схемы: одинаков на всех устройствах, не зависит от
 * названия и локального [PatternId].
 */
@JvmInline
value class PatternUuid private constructor(val value: String) {

    /** Фабричные функции [PatternUuid]. */
    companion object {
        /** Ключ из непустой строки. @throws IllegalArgumentException если она пустая. */
        fun create(value: String): PatternUuid = requireNotNull(createOrNull(value)) { "Пустой ключ схемы" }

        /** Возвращает [PatternUuid] или null для пустой строки. */
        fun createOrNull(value: String): PatternUuid? = if (value.isNotBlank()) PatternUuid(value) else null
    }
}
