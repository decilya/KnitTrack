package com.knittrack.app.presentation.feature_timer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.presentation.common.chart.CanvasPainter
import com.knittrack.app.presentation.common.chart.drawCurrentRow
import com.knittrack.app.presentation.common.chart.drawGrid
import com.knittrack.app.presentation.common.chart.drawOperations
import com.knittrack.app.presentation.common.chart.drawRowNumbers
import com.knittrack.app.presentation.common.chart.rememberCanvasPainter
import com.knittrack.app.presentation.common.labelRes
import com.knittrack.app.presentation.common.symbolLabel
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

private val MAX_CHART_HEIGHT = 240.dp

/**
 * Схема проекта на счётчике: только для чтения, текущий ряд подсвечен и сам
 * встаёт в середину окна. Под схемой сказано, как вязать этот ряд.
 *
 * @param chart Схема хотя бы с одним рядом.
 * @param currentRow Текущий ряд; null — по схеме ещё не начали, виден первый ряд.
 */
@Composable
internal fun ProjectChart(chart: Pattern, currentRow: PatternRow?, modifier: Modifier = Modifier) {
    val painter = rememberCanvasPainter(chart, columns = chart.content.columnCount.coerceAtLeast(1))
    val rowIndex = currentRow?.let(chart.content::indexOf)

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        ChartWindow(chart, painter, rowIndex)
        if (currentRow != null) RowReading(chart, currentRow)
    }
}

/** Окно со схемой, которое прокручивается к ряду [rowIndex]. */
@Composable
private fun ChartWindow(chart: Pattern, painter: CanvasPainter, rowIndex: Int?) {
    val geometry = painter.geometry
    val description = stringResource(R.string.project_pattern, chart.name.value)
    val scroll = rememberScrollState(initial = Int.MAX_VALUE)
    val density = LocalDensity.current
    LaunchedEffect(rowIndex, geometry) {
        val rowCenter = (geometry.layout.topOf(rowIndex ?: 0) + 0.5f) * geometry.cell
        val halfWindow = with(density) { MAX_CHART_HEIGHT.toPx() } / 2
        // До первого измерения положение неизвестно, и прокрутка от него ушла бы к началу.
        snapshotFlow { scroll.maxValue }.first { it != Int.MAX_VALUE }
        scroll.animateScrollTo((rowCenter - halfWindow).roundToInt().coerceAtLeast(0))
    }
    Box(Modifier.heightIn(max = MAX_CHART_HEIGHT).verticalScroll(scroll).horizontalScroll(rememberScrollState())) {
        val size = with(density) { Modifier.size(geometry.width.toDp(), geometry.height.toDp()) }
        Canvas(size.semantics { contentDescription = description }) {
            drawGrid(painter)
            drawRowNumbers(painter, chart)
            drawOperations(painter)
            if (rowIndex != null) drawCurrentRow(painter, rowIndex)
        }
    }
}

/** Номер ряда, направление и значения его символов. */
@Composable
private fun RowReading(chart: Pattern, row: PatternRow) {
    val direction = chart.getDirectionForRow(row)
    Text(
        text = stringResource(
            R.string.pattern_row_label_format,
            row.rowNumber.value,
            chart.content.rows.size,
            stringResource(direction.labelRes)
        ),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 8.dp)
    )
    val symbols = row.operations.map { it.symbol }.distinctBy { it.code }
    if (symbols.isNotEmpty()) {
        Text(
            text = symbols.map { "${it.textGlyph} — ${symbolLabel(it)}" }.joinToString(", "),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
    }
    if (chart.reading.hasWrongSideRows && direction == PatternDirection.LTR) {
        Text(
            text = stringResource(R.string.pattern_row_wrong_side),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
    }
}
