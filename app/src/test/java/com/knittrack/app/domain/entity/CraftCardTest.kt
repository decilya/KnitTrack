package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Расчёт петель и рядов по карточке вещи. */
class CraftCardTest {

    private val leg = Measurement("Обхват ноги", MeasurementAxis.WIDTH, CraftAmount.create(30.0))
    private val height = Measurement("Высота носка", MeasurementAxis.LENGTH, CraftAmount.create(20.5))

    /** Носки 42 размера из тетради: две петли и три ряда в сантиметре. */
    private val socks = CraftCard(
        swatch = Swatch(CraftAmount.create(1.0), beforeWash = gauge(2.0, 3.0)),
        fit = Fit(StretchPercent.create(7.0), StitchMultiple.create(4), HeelWidth.MEDIUM),
        measurements = listOf(height, leg)
    )

    private fun gauge(stitches: Double?, rows: Double?) =
        Gauge(stitches?.let(CraftAmount::create), rows?.let(CraftAmount::create))

    /** N = (O − O·S)·P с округлением до резинки 2×2, R = L·P, пятка — половина петель и на 4 ряда меньше. */
    @Test
    fun countsSocks() {
        assertEquals(56, socks.countFor(leg))
        assertEquals(62, socks.countFor(height))
        assertEquals(HeelPlan(stitches = 28, rows = 24), socks.heelPlan())
    }

    /** Растяжение меняет петли, но не ряды; минус делает вещь свободнее мерки. */
    @Test
    fun stretchChangesOnlyStitches() {
        val results = listOf(15.0, 3.0, 0.0, -10.0).associateWith { percent ->
            val card = socks.copy(fit = Fit(StretchPercent.create(percent)))
            card.countFor(leg) to card.countFor(height)
        }

        assertEquals(mapOf(15.0 to (51 to 62), 3.0 to (58 to 62), 0.0 to (60 to 62), -10.0 to (66 to 62)), results)
    }

    /** Считается по образцу после стирки, а на спицах полотно пока другой длины. */
    @Test
    fun washedSwatchIsUsed() {
        val card = socks.copy(swatch = Swatch(beforeWash = gauge(20.0, 32.0), afterWash = gauge(22.0, 30.0)), fit = Fit())
        val length = height.copy(centimeters = CraftAmount.create(32.0))

        assertEquals(66, card.countFor(leg))
        assertEquals(96, card.countFor(length))
        assertEquals(30.0, card.lengthOnNeedles(length))
        assertNull(socks.lengthOnNeedles(length))
    }

    /** Без мерки или образца расчёта нет, но и ошибки нет: в карточке ничего не обязательно. */
    @Test
    fun missingDataGivesNoResult() {
        assertNull(CraftCard().countFor(leg))
        assertNull(socks.countFor(leg.copy(centimeters = null)))
        assertNull(CraftCard(fit = Fit(heel = HeelWidth.WIDE)).heelPlan())
    }

    /** У бисера нет растяжения, стирки и пятки, даже если их заполнили до смены категории. */
    @Test
    fun beadingIgnoresKnittingFields() {
        val card = socks.copy(swatch = socks.swatch.copy(afterWash = gauge(5.0, 5.0))).applicableTo(Category.BEADING)

        assertEquals(60, card.countFor(leg))
        assertNull(card.heelPlan())
    }

    /** На нить макраме идёт четыре длины вещи, канва нужна с полями. */
    @Test
    fun materialIsEstimated() {
        val length = height.copy(centimeters = CraftAmount.create(50.0))

        assertEquals(200.0, CraftCard().cordFor(length))
        assertNull(CraftCard().cordFor(leg))
        assertEquals(65.0, CraftCard().fabricFor(length))
    }
}
