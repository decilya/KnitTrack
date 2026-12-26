package com.knittrack.app.presentation.feature_card

import com.knittrack.app.domain.entity.CardNotes
import com.knittrack.app.domain.entity.Fit
import com.knittrack.app.domain.entity.Gauge
import com.knittrack.app.domain.entity.HeelWidth
import com.knittrack.app.domain.entity.CraftAmount
import com.knittrack.app.domain.entity.CraftCard
import com.knittrack.app.domain.entity.Materials
import com.knittrack.app.domain.entity.Measurement
import com.knittrack.app.domain.entity.MeasurementAxis
import com.knittrack.app.domain.entity.StitchMultiple
import com.knittrack.app.domain.entity.StretchPercent
import com.knittrack.app.domain.entity.Swatch
import java.io.Serializable
import java.math.BigDecimal

/** Мерка, как её набирают. */
data class MeasurementForm(
    val name: String = "",
    val axis: MeasurementAxis = MeasurementAxis.WIDTH,
    val centimeters: String = ""
) : Serializable {
    /** Мерка из того, что набрано; недописанное число считается пустым. */
    fun toMeasurement() = Measurement(name.trim(), axis, amount(centimeters))
}

/** Петли и ряды образца, как их набирают. */
data class GaugeForm(val stitches: String = "", val rows: String = "") : Serializable

/** Записи своими словами. */
data class NotesForm(val recipient: String = "", val size: String = "", val remarks: String = "") : Serializable

/** Материал и инструмент своими словами. */
data class MaterialsForm(
    val name: String = "",
    val thickness: String = "",
    val colors: String = "",
    val tool: String = ""
) : Serializable

/**
 * Карточка, как её набирают: числа остаются текстом, пока их не дописали.
 * Serializable — чтобы черновик пережил выгрузку приложения из памяти.
 */
data class CardForm(
    val notes: NotesForm = NotesForm(),
    val materials: MaterialsForm = MaterialsForm(),
    val swatchSide: String = "10",
    val beforeWash: GaugeForm = GaugeForm(),
    val afterWash: GaugeForm = GaugeForm(),
    val stretch: String = "0",
    val multiple: String = "1",
    val heel: HeelWidth? = null,
    val measurements: List<MeasurementForm> = emptyList()
) : Serializable {

    /** Все числа понятны; пустое поле — не ошибка. */
    val isValid: Boolean
        get() = isStretchValid(stretch) && isMultipleValid(multiple) &&
            (listOf(swatchSide) + beforeWash.numbers() + afterWash.numbers() + measurements.map { it.centimeters })
                .all(::isAmountValid)

    /** Карточка из того, что уже можно разобрать: по ней расчёт виден сразу. */
    fun toCard() = CraftCard(
        notes = CardNotes(notes.recipient.textOrNull(), notes.size.textOrNull(), notes.remarks.textOrNull()),
        materials = Materials(
            name = materials.name.textOrNull(),
            thickness = materials.thickness.textOrNull(),
            colors = materials.colors.textOrNull(),
            tool = materials.tool.textOrNull()
        ),
        swatch = Swatch(amount(swatchSide) ?: Swatch.DEFAULT_SIDE, beforeWash.toGauge(), afterWash.toGauge()),
        fit = Fit(
            stretch = number(stretch)?.let(StretchPercent::createOrNull) ?: StretchPercent.NONE,
            multiple = multiple.trim().toIntOrNull()?.let(StitchMultiple::createOrNull) ?: StitchMultiple.ANY,
            heel = heel
        ),
        measurements = measurements.filterNot { it.name.isBlank() && it.centimeters.isBlank() }
            .map(MeasurementForm::toMeasurement)
    )

    /** Проверка полей и чтение карточки. */
    companion object {
        /** Пусто или годная величина. */
        fun isAmountValid(text: String): Boolean = text.isBlank() || amount(text) != null

        /** Пусто или допустимый процент. */
        fun isStretchValid(text: String): Boolean =
            text.isBlank() || number(text)?.let(StretchPercent::createOrNull) != null

        /** Пусто или допустимая кратность. */
        fun isMultipleValid(text: String): Boolean =
            text.isBlank() || text.trim().toIntOrNull()?.let(StitchMultiple::createOrNull) != null

        /** Форма с данными сохранённой карточки. */
        fun of(card: CraftCard) = CardForm(
            notes = NotesForm(
                recipient = card.notes.recipient.orEmpty(),
                size = card.notes.size.orEmpty(),
                remarks = card.notes.remarks.orEmpty()
            ),
            materials = MaterialsForm(
                name = card.materials.name.orEmpty(),
                thickness = card.materials.thickness.orEmpty(),
                colors = card.materials.colors.orEmpty(),
                tool = card.materials.tool.orEmpty()
            ),
            swatchSide = card.swatch.side.value.asInput(),
            beforeWash = card.swatch.beforeWash.toForm(),
            afterWash = card.swatch.afterWash.toForm(),
            stretch = card.fit.stretch.value.asInput(),
            multiple = card.fit.multiple.value.toString(),
            heel = card.fit.heel,
            measurements = card.measurements.map { MeasurementForm(it.name, it.axis, it.centimeters.asInput()) }
        )
    }
}

private fun GaugeForm.numbers() = listOf(stitches, rows)

private fun GaugeForm.toGauge() = Gauge(amount(stitches), amount(rows))

private fun Gauge.toForm() = GaugeForm(stitches.asInput(), rows.asInput())

private fun String.textOrNull(): String? = trim().ifEmpty { null }

/** Дробную часть отделяют и запятой, и точкой. */
private fun number(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

private fun amount(text: String): CraftAmount? = number(text)?.let(CraftAmount::createOrNull)

private fun CraftAmount?.asInput(): String = this?.value?.asInput().orEmpty()

/** 10.0 показывается как «10». */
private fun Double.asInput(): String = BigDecimal.valueOf(this).stripTrailingZeros().toPlainString()
