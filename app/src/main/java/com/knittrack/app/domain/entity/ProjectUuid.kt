package com.knittrack.app.domain.entity

/** Устойчивый идентификатор проекта: одинаков на всех устройствах, в отличие от локального [ProjectId]. */
@JvmInline
value class ProjectUuid private constructor(val value: String) {

    /** Фабричные функции [ProjectUuid]. */
    companion object {
        /** Ключ из непустой строки. @throws IllegalArgumentException если она пустая. */
        fun create(value: String): ProjectUuid = requireNotNull(createOrNull(value)) { "Пустой ключ проекта" }

        /** Возвращает [ProjectUuid] или null для пустой строки. */
        fun createOrNull(value: String): ProjectUuid? = if (value.isNotBlank()) ProjectUuid(value) else null
    }
}
