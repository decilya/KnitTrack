package com.knittrack.app.presentation.feature_timer

import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.rememberScrollable2DState
import androidx.compose.foundation.gestures.scrollable2D
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.verticalScrollAxisRange
import com.knittrack.app.R
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.presentation.common.chart.CanvasPainter
import com.knittrack.app.presentation.common.chart.ChartViewport
import com.knittrack.app.presentation.common.chart.drawCurrentRow
import com.knittrack.app.presentation.common.chart.drawGrid
import com.knittrack.app.presentation.common.chart.drawOperations
import com.knittrack.app.presentation.common.chart.drawRowNumbers

/**
 * Окно со схемой: один палец двигает, два увеличивают, а при смене ряда [rowIndex]
 * окно само ставит его в середину.
 *
 * @param rowIndex Текущий ряд; null — по схеме ещё не начали, виден первый.
 * @param fitWidth Вначале растянуть схему на ширину окна.
 */
@Composable
internal fun ChartWindow(
    chart: Pattern,
    painter: CanvasPainter,
    rowIndex: Int?,
    modifier: Modifier = Modifier,
    fitWidth: Boolean = false
) {
    val geometry = painter.geometry
    val rowCenter = (geometry.layout.topOf(rowIndex ?: 0) + 0.5f) * geometry.cell
    val description = stringResource(R.string.project_pattern, chart.name.value)

    BoxWithConstraints(modifier.clipToBounds()) {
        val window = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val content = Size(geometry.width, geometry.height)
        var savedScale by rememberSaveable(chart.id.value) {
            mutableFloatStateOf(if (fitWidth) ChartViewport.fittingWidth(content, window) else 1f)
        }
        val viewport = remember(window, content) {
            mutableStateOf(ChartViewport(content, window, savedScale).centeredOn(rowCenter))
        }
        LaunchedEffect(rowCenter) {
            val start = viewport.value.offset
            animate(initialValue = 0f, targetValue = 1f) { fraction, _ ->
                viewport.value = viewport.value.run { movedTo(lerp(start, centeredOn(rowCenter).offset, fraction)) }
            }
        }
        val drag = rememberScrollable2DState { delta ->
            val before = viewport.value
            viewport.value = before.movedBy(delta)
            viewport.value.offset - before.offset
        }
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(viewport) {
                    detectPinch { centroid, zoom, pan ->
                        viewport.value = viewport.value.zoomedAt(centroid, zoom).movedBy(pan)
                        savedScale = viewport.value.scale
                    }
                }
                .scrollable2D(drag)
                .semantics {
                    contentDescription = description
                    verticalScrollAxisRange = viewport.value.verticalRange()
                }
        ) {
            val view = viewport.value
            withTransform({
                translate(view.offset.x, view.offset.y)
                scale(view.scale, view.scale, pivot = Offset.Zero)
            }) {
                drawGrid(painter)
                drawRowNumbers(painter, chart)
                drawOperations(painter)
                if (rowIndex != null) drawCurrentRow(painter, rowIndex)
            }
        }
    }
}

private fun ChartViewport.verticalRange() = ScrollAxisRange(
    value = { -offset.y.coerceAtMost(0f) },
    maxValue = { (content.height * scale - window.height).coerceAtLeast(0f) }
)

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
