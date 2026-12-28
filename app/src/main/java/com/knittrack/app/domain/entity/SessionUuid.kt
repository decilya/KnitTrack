package com.knittrack.app.domain.entity

/** Устойчивый идентификатор сессии: одинаков на всех устройствах, в отличие от локального [SessionId]. */
@JvmInline
value class SessionUuid private constructor(val value: String) {

    /** Фабричные функции [SessionUuid]. */
    companion object {
        /** Ключ из непустой строки. @throws IllegalArgumentException если она пустая. */
        fun create(value: String): SessionUuid = requireNotNull(createOrNull(value)) { "Пустой ключ сессии" }

        /** Возвращает [SessionUuid] или null для пустой строки. */
        fun createOrNull(value: String): SessionUuid? = if (value.isNotBlank()) SessionUuid(value) else null
    }
}
