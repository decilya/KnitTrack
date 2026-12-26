package com.knittrack.app.domain.entity

/**
 * На сколько процентов вещь у́же мерки, потому что полотно тянется.
 * Меньше нуля — вещь свободнее мерки.
 */
@JvmInline
value class StretchPercent private constructor(val value: Double) {
    /** Фабричные функции и границы [StretchPercent]. */
    companion object {
        private val ALLOWED = -50.0..50.0
        val NONE = StretchPercent(0.0)

        /** Создаёт процент или бросает IllegalArgumentException. */
        fun create(value: Double): StretchPercent =
            requireNotNull(createOrNull(value)) { "Растяжение должно быть в пределах $ALLOWED: $value" }

        /** Создаёт процент или возвращает null вне допустимых границ. */
        fun createOrNull(value: Double): StretchPercent? = if (value in ALLOWED) StretchPercent(value) else null

        /** Создаёт процент; вне границ растяжение не учитывается. */
        fun createOrDefault(value: Double): StretchPercent = createOrNull(value) ?: NONE
    }
}

/** Чему кратно число петель: резинке 1×1 нужно 2, резинке 2×2 — 4, узору — его раппорт. */
@JvmInline
value class StitchMultiple private constructor(val value: Int) {
    /** Фабричные функции и границы [StitchMultiple]. */
    companion object {
        private val ALLOWED = 1..100
        val ANY = StitchMultiple(1)

        /** Создаёт кратность или бросает IllegalArgumentException. */
        fun create(value: Int): StitchMultiple =
            requireNotNull(createOrNull(value)) { "Кратность должна быть в пределах $ALLOWED: $value" }

        /** Создаёт кратность или возвращает null вне допустимых границ. */
        fun createOrNull(value: Int): StitchMultiple? = if (value in ALLOWED) StitchMultiple(value) else null

        /** Создаёт кратность; вне границ подходит любое число петель. */
        fun createOrDefault(value: Int): StitchMultiple = createOrNull(value) ?: ANY
    }
}

/**
 * Ширина пятки носка.
 *
 * @property fewerRows На сколько рядов стенка пятки короче, чем в ней петель.
 */
enum class HeelWidth(val fewerRows: Int) {
    NARROW(2),
    MEDIUM(4),
    WIDE(6);

    /** Поиск [HeelWidth] по имени. */
    companion object {
        /** Ширина по имени или null, если имя неизвестно. */
        fun fromNameOrNull(name: String): HeelWidth? = entries.firstOrNull { it.name == name }
    }
}

/**
 * Посадка вещи.
 *
 * @property heel Ширина пятки; null — вяжут не носок.
 */
data class Fit(
    val stretch: StretchPercent = StretchPercent.NONE,
    val multiple: StitchMultiple = StitchMultiple.ANY,
    val heel: HeelWidth? = null
)
