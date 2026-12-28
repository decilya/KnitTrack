package com.knittrack.app.presentation.common.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/**
 * Где стоит схема, которая помещается в окно целиком.
 *
 * @property horizontal какая доля свободного места остаётся слева.
 * @property vertical какая доля свободного места остаётся сверху.
 */
internal enum class ChartAnchor(val horizontal: Float, val vertical: Float) {
    /** Посередине: схему только читают. */
    CENTER(0.5f, 0.5f),

    /** Слева внизу, у первой петли: при правке новые ряды и столбцы не сдвигают остальные. */
    FIRST_STITCH(0f, 1f)
}

/**
 * Какая часть схемы видна в окне. Схема не уходит за край дальше, чем нужно.
 *
 * @property content размер схемы без увеличения.
 * @property window размер окна.
 * @property scale увеличение.
 * @property offset где в окне левый верхний угол схемы.
 * @property anchor место схемы, которая помещается целиком.
 */
internal data class ChartViewport(
    val content: Size,
    val window: Size,
    val scale: Float = 1f,
    val offset: Offset = Offset.Zero,
    val anchor: ChartAnchor = ChartAnchor.CENTER
) {
    /**
     * Сдвиг от начала схемы — её левого нижнего угла, стоящего в углу окна.
     * В отличие от [offset], не меняется, когда в схему добавляют ряд.
     */
    val pan: Offset get() = offset - startOffset

    private val startOffset: Offset get() = Offset(0f, window.height - content.height * scale)

    /** Сдвигает схему на [pan] от её начала, не дальше края. */
    fun pannedTo(pan: Offset): ChartViewport = movedTo(startOffset + pan)

    /** Точка схемы без увеличения, которая видна в точке окна [point]. */
    fun contentAt(point: Offset): Offset = (point - offset) / scale

    /** Часть схемы без увеличения, которую видно в окне. */
    val visible: Rect get() = Rect(contentAt(Offset.Zero), window / scale)

    /** Сдвигает схему на [delta], не дальше края. */
    fun movedBy(delta: Offset): ChartViewport = movedTo(offset + delta)

    /** Ставит угол схемы в [target], не дальше края. */
    fun movedTo(target: Offset): ChartViewport = copy(
        offset = Offset(
            x = target.x.within(window.width, content.width * scale, anchor.horizontal),
            y = target.y.within(window.height, content.height * scale, anchor.vertical)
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

    private fun Float.within(window: Float, content: Float, freeShare: Float): Float =
        if (content <= window) (window - content) * freeShare else coerceIn(window - content, 0f)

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
