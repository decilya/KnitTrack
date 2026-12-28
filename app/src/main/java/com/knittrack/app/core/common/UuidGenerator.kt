package com.knittrack.app.core.common

import java.util.UUID
import javax.inject.Inject

/** Выдаёт устойчивые ключи новым записям; единственное место, где они появляются. */
class UuidGenerator @Inject constructor() {

    /** Новый случайный ключ. */
    fun next(): String = UUID.randomUUID().toString()
}
