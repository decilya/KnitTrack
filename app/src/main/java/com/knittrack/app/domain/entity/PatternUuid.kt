package com.knittrack.app.domain.entity

/**
 * Устойчивый идентификатор схемы: одинаков на всех устройствах, не зависит от
 * названия и локального [PatternId].
 */
@JvmInline
value class PatternUuid private constructor(val value: String) {

    /** Фабричные функции [PatternUuid]. */
    companion object {
        /** Возвращает [PatternUuid] или null для пустой строки. */
        fun createOrNull(value: String): PatternUuid? = if (value.isNotBlank()) PatternUuid(value) else null
    }
}
