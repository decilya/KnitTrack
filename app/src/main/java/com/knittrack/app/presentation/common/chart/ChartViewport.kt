package com.knittrack.app.presentation.common.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size

/**
 * Какая часть схемы видна в окне. Схема не уходит за край дальше, чем нужно,
 * а если помещается целиком — стоит посередине.
 *
 * @property content размер схемы без увеличения.
 * @property window размер окна.
 * @property scale увеличение.
 * @property offset где в окне левый верхний угол схемы.
 */
internal data class ChartViewport(
    val content: Size,
    val window: Size,
    val scale: Float = 1f,
    val offset: Offset = Offset.Zero
) {
    /** Сдвигает схему на [delta], не дальше края. */
    fun movedBy(delta: Offset): ChartViewport = movedTo(offset + delta)

    /** Ставит угол схемы в [target], не дальше края. */
    fun movedTo(target: Offset): ChartViewport = copy(
        offset = Offset(
            x = target.x.within(window.width, content.width * scale),
            y = target.y.within(window.height, content.height * scale)
        )
    )

    /** Меняет увеличение в [zoom] раз; точка схемы под [centroid] остаётся под пальцами. */
    fun zoomedAt(centroid: Offset, zoom: Float): ChartViewport {
        val newScale = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
        return copy(scale = newScale).movedTo(centroid - (centroid - offset) * (newScale / scale))
    }

    /** Ставит точку схемы на высоте [contentY] в середину окна. */
    fun centeredOn(contentY: Float): ChartViewport =
        movedTo(offset.copy(y = window.height / 2 - contentY * scale))

    private fun Float.within(window: Float, content: Float): Float =
        if (content <= window) (window - content) / 2 else coerceIn(window - content, 0f)

    companion object {
        /** Наименьшее увеличение: клетка ещё различима. */
        const val MIN_SCALE = 0.5f

        /** Наибольшее увеличение. */
        const val MAX_SCALE = 4f

        /** Увеличение, при котором схема занимает всю ширину окна, но не становится огромной. */
        fun fittingWidth(content: Size, window: Size): Float =
            (window.width / content.width).coerceIn(MIN_SCALE, FIT_MAX_SCALE)

        private const val FIT_MAX_SCALE = 2f
    }
}
