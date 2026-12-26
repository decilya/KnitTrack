package com.knittrack.app.domain.entity

import kotlin.math.roundToInt

/** Во что пересчитывается мерка. Петля здесь — любая единица ряда: в бисере это бусина, в макраме узел. */
enum class MeasurementAxis {
    /** Обхват или ширина: в петли. */
    WIDTH,

    /** Высота или длина: в ряды. */
    LENGTH;

    /** Поиск [MeasurementAxis] по имени. */
    companion object {
        /** Ось по имени или null, если имя неизвестно. */
        fun fromNameOrNull(name: String): MeasurementAxis? = entries.firstOrNull { it.name == name }
    }
}

/**
 * Мерка с человека или вещи.
 *
 * @property centimeters Размер; null — ещё не сняли.
 */
data class Measurement(val name: String, val axis: MeasurementAxis, val centimeters: CraftAmount?)

/** Записи своими словами; null — не заполнено. */
data class CardNotes(val recipient: String? = null, val size: String? = null, val remarks: String? = null)

/**
 * Из чего и чем делают; null — не заполнено.
 *
 * @property name Пряжа, бисер или шнур.
 * @property thickness Толщина пряжи и шнура, размер бусин.
 * @property tool Спицы, крючок или игла.
 */
data class Materials(
    val name: String? = null,
    val thickness: String? = null,
    val colors: String? = null,
    val tool: String? = null
)

/** Пятка носка: петли и ряды её стенки. */
data class HeelPlan(val stitches: Int, val rows: Int)

/**
 * Карточка вещи, которую заполняют до начала работы. Необязательно всё: считается
 * то, для чего хватает данных. Результаты не хранятся, поэтому не устаревают.
 */
data class CraftCard(
    val notes: CardNotes = CardNotes(),
    val materials: Materials = Materials(),
    val swatch: Swatch = Swatch(),
    val fit: Fit = Fit(),
    val measurements: List<Measurement> = emptyList()
) {
    /**
     * Карточка без того, что в этом виде работы не бывает. Лишнее остаётся
     * в исходной карточке: категорию могли выбрать по ошибке.
     */
    fun applicableTo(category: Category): CraftCard = copy(
        swatch = if (category.isElastic) swatch else swatch.copy(afterWash = Gauge()),
        fit = fit.copy(
            stretch = if (category.isElastic) fit.stretch else StretchPercent.NONE,
            heel = fit.heel.takeIf { category == Category.KNITTING }
        )
    )

    /** Петли для обхвата или ряды для длины; null — не хватает мерки или образца. */
    fun countFor(measurement: Measurement): Int? = when (measurement.axis) {
        MeasurementAxis.WIDTH -> stitchesFor(measurement)
        MeasurementAxis.LENGTH -> rowsFor(measurement)
    }

    /** Какой длины полотно должно быть на спицах, чтобы после стирки сошлось с меркой. */
    fun lengthOnNeedles(measurement: Measurement): Double? {
        val rows = if (measurement.axis == MeasurementAxis.LENGTH) rowsFor(measurement) else null
        return rows?.let { count -> swatch.rowsPerCmOnNeedles?.let { count / it } }
    }

    /** Сколько канвы нужно на эту сторону вышивки вместе с полями под раму. */
    fun fabricFor(measurement: Measurement): Double? = measurement.centimeters?.let { it.value + 2 * FABRIC_MARGIN_CM }

    /** Наименьшая длина шнура в сантиметрах на одну нить макраме. Сложенной вдвое нужно в два раза больше. */
    fun cordFor(measurement: Measurement): Double? =
        measurement.centimeters?.takeIf { measurement.axis == MeasurementAxis.LENGTH }?.let { it.value * CORD_FACTOR }

    /** Пятка от первого обхвата: на неё идёт половина петель. */
    fun heelPlan(): HeelPlan? {
        val around = measurements.firstOrNull { it.axis == MeasurementAxis.WIDTH }?.let(::stitchesFor)
        val heelStitches = around?.div(2)
        val rows = fit.heel?.let { heel -> heelStitches?.minus(heel.fewerRows) }
        return if (heelStitches != null && rows != null && rows > 0) HeelPlan(heelStitches, rows) else null
    }

    private fun stitchesFor(measurement: Measurement): Int? {
        val width = measurement.centimeters?.let { it.value * (1 - fit.stretch.value / PERCENT) }
        val exact = width?.let { cm -> swatch.stitchesPerCm?.let { cm * it } }
        val multiple = fit.multiple.value
        return exact?.let { (it / multiple).roundToInt().coerceAtLeast(1) * multiple }
    }

    private fun rowsFor(measurement: Measurement): Int? =
        measurement.centimeters?.let { cm -> swatch.rowsPerCm?.let { (cm.value * it).roundToInt().coerceAtLeast(1) } }

    private companion object {
        const val PERCENT = 100.0

        /** Узлы съедают длину: шнур берут вчетверо длиннее вещи. */
        const val CORD_FACTOR = 4

        /** Поле канвы с каждой стороны: около трёх дюймов. */
        const val FABRIC_MARGIN_CM = 7.5
    }
}
