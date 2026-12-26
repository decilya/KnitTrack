package com.knittrack.app.domain.entity

/** Сколько петель и рядов уместилось на образце; null — не считали. */
data class Gauge(val stitches: CraftAmount? = null, val rows: CraftAmount? = null)

/**
 * Образец: с него начинают расчёт вещи.
 *
 * @property side Сторона квадрата, на котором считали, в сантиметрах.
 * @property beforeWash Плотность сразу после вязания.
 * @property afterWash Плотность после стирки: такой вещь будет в носке.
 */
data class Swatch(
    val side: CraftAmount = DEFAULT_SIDE,
    val beforeWash: Gauge = Gauge(),
    val afterWash: Gauge = Gauge()
) {
    /** Петель в сантиметре готовой вещи: после стирки, а если её не было — до. */
    val stitchesPerCm: Double? get() = perCm(afterWash.stitches ?: beforeWash.stitches)

    /** Рядов в сантиметре готовой вещи: после стирки, а если её не было — до. */
    val rowsPerCm: Double? get() = perCm(afterWash.rows ?: beforeWash.rows)

    /** Рядов в сантиметре, пока вещь на спицах; null — разницу со стиркой не измеряли. */
    val rowsPerCmOnNeedles: Double? get() = if (afterWash.rows == null) null else perCm(beforeWash.rows)

    private fun perCm(count: CraftAmount?): Double? = count?.let { it.value / side.value }

    /** Обычный размер образца. */
    companion object {
        /** Плотность принято считать на десяти сантиметрах. */
        val DEFAULT_SIDE = CraftAmount.create(10.0)
    }
}
