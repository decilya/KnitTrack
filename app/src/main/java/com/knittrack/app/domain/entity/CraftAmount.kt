package com.knittrack.app.domain.entity

/**
 * Положительная величина с карточки: сантиметры, петли или ряды образца.
 * Бывает дробной: на образце помещается и 22,5 петли.
 */
@JvmInline
value class CraftAmount private constructor(val value: Double) {
    /** Фабричные функции и границы [CraftAmount]. */
    companion object {
        private val ALLOWED = 0.1..1000.0

        /** Создаёт величину или бросает IllegalArgumentException. */
        fun create(value: Double): CraftAmount =
            requireNotNull(createOrNull(value)) { "Величина должна быть в пределах $ALLOWED: $value" }

        /** Создаёт величину или возвращает null вне допустимых границ. */
        fun createOrNull(value: Double): CraftAmount? = if (value in ALLOWED) CraftAmount(value) else null
    }
}
