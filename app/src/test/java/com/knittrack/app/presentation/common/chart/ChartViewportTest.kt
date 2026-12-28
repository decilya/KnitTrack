package com.knittrack.app.presentation.common.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

/** Окно схемы: увеличение под пальцами и края. */
class ChartViewportTest {

    private val view = ChartViewport(content = Size(1000f, 2000f), window = Size(400f, 500f))

    /** Точка схемы между пальцами остаётся на месте и при увеличении, и при уменьшении. */
    @Test
    fun zoomKeepsPointUnderFingers() {
        val fingers = Offset(150f, 300f)
        val start = view.movedTo(Offset(-300f, -700f))

        for (zoom in listOf(2f, 0.8f)) {
            val zoomed = start.zoomedAt(fingers, zoom)

            assertEquals(zoom, zoomed.scale)
            assertEquals(0f, (start.contentAt(fingers) - zoomed.contentAt(fingers)).getDistance(), 0.01f)
        }
    }

    /** Увеличение ограничено с обеих сторон. */
    @Test
    fun zoomIsLimited() {
        val scales = listOf(100f, 0.001f).map { view.zoomedAt(Offset.Zero, it).scale }

        assertEquals(listOf(ChartViewport.MAX_SCALE, ChartViewport.MIN_SCALE), scales)
    }

    /** За край схему не утащить, а поместившаяся целиком стоит посередине. */
    @Test
    fun chartStaysInWindow() {
        assertEquals(Offset(0f, 0f), view.movedBy(Offset(900f, 900f)).offset)
        assertEquals(Offset(-600f, -1500f), view.movedBy(Offset(-9000f, -9000f)).offset)
        assertEquals(Offset(150f, 200f), view.copy(content = Size(100f, 100f)).movedBy(Offset(70f, 70f)).offset)
    }

    /** При правке новый ряд сверху не сдвигает остальные, помещается схема в окно или нет. */
    @Test
    fun newRowKeepsTheOthersInPlace() {
        for (height in listOf(100f, 2000f)) {
            val before = view.copy(content = Size(100f, height), anchor = ChartAnchor.FIRST_STITCH).pannedTo(Offset(0f, 30f))
            val after = before.copy(content = Size(100f, height + 32f)).pannedTo(before.pan)

            assertEquals(before.offset.y + height, after.offset.y + height + 32f, 0.01f)
        }
    }

    /** Видимая часть схемы считается без увеличения. */
    @Test
    fun visiblePartFollowsZoomAndShift() {
        val shifted = view.copy(scale = 2f).movedTo(Offset(-100f, -300f))

        assertEquals(Rect(left = 50f, top = 150f, right = 250f, bottom = 400f), shifted.visible)
    }

    /** Ряд встаёт в середину окна при любом увеличении. */
    @Test
    fun rowIsCentered() {
        for (scale in listOf(1f, 2f)) {
            val centered = view.copy(scale = scale).centeredOn(1000f)

            assertEquals(1000f, centered.contentAt(Offset(0f, 250f)).y, 0.01f)
        }
    }
}
