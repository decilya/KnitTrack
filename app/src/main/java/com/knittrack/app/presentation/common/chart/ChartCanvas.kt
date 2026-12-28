package com.knittrack.app.presentation.common.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.rememberScrollable2DState
import androidx.compose.foundation.gestures.scrollable2D
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged

/**
 * Холст схемы: один палец двигает её, два увеличивают.
 *
 * @param viewport Что видно сейчас. Функция, а не значение: за кадр бывает несколько сдвигов подряд.
 * @param onViewportChange Схему сдвинули или увеличили.
 * @param onDraw Рисует схему в её собственных координатах; получает часть, которую видно.
 */
@Composable
internal fun ChartCanvas(
    viewport: () -> ChartViewport,
    onViewportChange: (ChartViewport) -> Unit,
    modifier: Modifier = Modifier,
    onDraw: DrawScope.(visible: Rect) -> Unit
) {
    val current by rememberUpdatedState(viewport)
    val change by rememberUpdatedState(onViewportChange)
    val drag = rememberScrollable2DState { delta ->
        val before = current()
        val after = before.movedBy(delta)
        change(after)
        after.offset - before.offset
    }
    Canvas(
        modifier
            .clipToBounds()
            .pointerInput(Unit) {
                detectPinch { centroid, zoom, pan -> change(current().zoomedAt(centroid, zoom).movedBy(pan)) }
            }
            .scrollable2D(drag)
    ) {
        val view = viewport()
        withTransform({
            translate(view.offset.x, view.offset.y)
            scale(view.scale, view.scale, pivot = Offset.Zero)
        }) { onDraw(view.visible) }
    }
}

/** Замечает только жест двумя пальцами и забирает его себе; один палец остаётся прокрутке. */
private suspend fun PointerInputScope.detectPinch(onPinch: (centroid: Offset, zoom: Float, pan: Offset) -> Unit) =
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        do {
            // Initial: раньше прокрутки, иначе она успела бы увести схему.
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.count { it.pressed && it.previousPressed } > 1) {
                onPinch(event.calculateCentroid(), event.calculateZoom(), event.calculatePan())
                event.changes.forEach { if (it.positionChanged()) it.consume() }
            }
        } while (event.changes.any { it.pressed })
    }
