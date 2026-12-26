package com.knittrack.app.presentation.feature_card

import com.knittrack.app.domain.entity.CraftCard
import com.knittrack.app.domain.entity.HeelWidth
import com.knittrack.app.domain.entity.MeasurementAxis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Набранный текст превращается в карточку и обратно. */
class CardFormTest {

    private val filled = CardForm(
        notes = NotesForm("Илья", "42", "Пятка классическая"),
        materials = MaterialsForm("Слонимская", "300 м", "серый", "4 и 3.5"),
        beforeWash = GaugeForm("22.5", "30"),
        afterWash = GaugeForm("21", ""),
        stretch = "7",
        multiple = "4",
        heel = HeelWidth.NARROW,
        measurements = listOf(MeasurementForm("Обхват ноги", MeasurementAxis.WIDTH, "32.5"))
    )

    /** Сохранённая карточка открывается такой же, какой её набрали. */
    @Test
    fun formSurvivesSaving() = assertEquals(filled, CardForm.of(filled.toCard()))

    /** Пустая форма годится, и карточка из неё пустая. */
    @Test
    fun emptyFormIsValid() {
        val blank = CardForm(swatchSide = "", stretch = "", multiple = "", measurements = listOf(MeasurementForm()))

        assertTrue(blank.isValid)
        assertEquals(CraftCard(), blank.toCard())
    }

    /** Дробь пишут через запятую. */
    @Test
    fun commaIsAccepted() {
        val form = CardForm(measurements = listOf(MeasurementForm("Стопа", centimeters = " 25,5 ")))

        assertTrue(form.isValid)
        assertEquals(25.5, form.toCard().measurements.single().centimeters?.value)
    }

    /** Непонятное число не даёт сохранить, где бы оно ни стояло. */
    @Test
    fun wrongNumbersAreFound() {
        val broken = listOf(
            filled.copy(swatchSide = "0"),
            filled.copy(beforeWash = GaugeForm(stitches = "-2")),
            filled.copy(afterWash = GaugeForm(rows = "abc")),
            filled.copy(stretch = "80"),
            filled.copy(multiple = "2,5"),
            filled.copy(measurements = listOf(MeasurementForm("Стопа", centimeters = "NaN")))
        )

        broken.forEach { assertFalse("$it", it.isValid) }
    }
}
