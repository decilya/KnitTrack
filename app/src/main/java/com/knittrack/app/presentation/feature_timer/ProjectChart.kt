package com.knittrack.app.presentation.feature_timer

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.presentation.common.chart.rememberCanvasPainter
import com.knittrack.app.presentation.common.labelRes
import com.knittrack.app.presentation.common.symbolLabel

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
    val height = with(LocalDensity.current) { painter.geometry.height.toDp() }.coerceAtMost(MAX_CHART_HEIGHT)

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        ChartWindow(chart, painter, rowIndex, Modifier.fillMaxWidth().height(height))
        if (currentRow != null) RowReading(chart, currentRow)
    }
}

/** Номер ряда в схеме и куда его вязать. */
@Composable
internal fun rowPosition(chart: Pattern, row: PatternRow): String = stringResource(
    R.string.pattern_row_label_format,
    row.rowNumber.value,
    chart.content.rows.size,
    stringResource(chart.getDirectionForRow(row).labelRes)
)

/** Номер ряда, направление и значения его символов. */
@Composable
private fun RowReading(chart: Pattern, row: PatternRow) {
    Text(
        text = rowPosition(chart, row),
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
    if (chart.reading.hasWrongSideRows && chart.getDirectionForRow(row) == PatternDirection.LTR) {
        Text(
            text = stringResource(R.string.pattern_row_wrong_side),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
    }
}
