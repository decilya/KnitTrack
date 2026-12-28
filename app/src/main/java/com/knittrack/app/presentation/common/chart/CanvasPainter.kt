package com.knittrack.app.presentation.common.chart

import android.graphics.Color as AndroidColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.model.ChartLayout

private val CELL_SIZE = 32.dp
private val HEADER_WIDTH = 40.dp

/** Сколько измеренных номеров и знаков помнить: с запасом на всё, что бывает видно сразу. */
private const val MEASURED_TEXTS = 256

/** Размеры, цвета и шрифты для отрисовки [pattern] на сетке в [columns] колонок. */
@Composable
internal fun rememberCanvasPainter(pattern: Pattern, columns: Int): CanvasPainter {
    val density = LocalDensity.current
    val geometry = remember(pattern.content, columns, density) {
        with(density) { CanvasGeometry(CELL_SIZE.toPx(), HEADER_WIDTH.toPx(), ChartLayout(pattern.content), columns) }
    }
    val style = CanvasStyle(
        stitch = MaterialTheme.colorScheme.surfaceVariant,
        grid = MaterialTheme.colorScheme.outline,
        highlight = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
        currentRow = MaterialTheme.colorScheme.secondary,
        rowNumber = TextStyle(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant),
        glyph = TextStyle(fontSize = 14.sp)
    )
    return CanvasPainter(geometry, style, rememberTextMeasurer(MEASURED_TEXTS))
}

/** Цвет из HEX или [fallback], если он не задан или записан неверно. */
internal fun colorOrDefault(hex: String?, fallback: Color): Color =
    hex?.let { value ->
        try {
            Color(AndroidColor.parseColor(value))
        } catch (e: IllegalArgumentException) {
            fallback
        }
    } ?: fallback
