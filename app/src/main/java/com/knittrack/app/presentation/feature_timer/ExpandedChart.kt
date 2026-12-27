package com.knittrack.app.presentation.feature_timer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.core.common.formatElapsedTime
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.presentation.common.chart.rememberCanvasPainter

/**
 * Схема на весь экран. Таймер идёт дальше, а ряды считаются в узкой полосе под схемой.
 *
 * @param chart Схема хотя бы с одним рядом.
 * @param onCollapse Возврат к счётчику; его же вызывает системная «назад».
 */
@Composable
internal fun ExpandedChart(
    chart: Pattern,
    state: TimerContract.State,
    onIntent: (TimerContract.Intent) -> Unit,
    onCollapse: () -> Unit
) {
    BackHandler(onBack = onCollapse)
    val row = state.currentRow
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            ChartWindow(
                chart = chart,
                painter = rememberCanvasPainter(chart, columns = chart.content.columnCount.coerceAtLeast(1)),
                rowIndex = row?.let(chart.content::indexOf),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                fitWidth = true
            )
            if (row != null) {
                Text(
                    text = rowPosition(chart, row),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            RepeatLabel(state.repeatPosition)
            CounterStrip(state, onIntent, onCollapse)
        }
    }
}

/** «−», ряды проекта, «+1», время и возврат в одну строку. */
@Composable
private fun CounterStrip(
    state: TimerContract.State,
    onIntent: (TimerContract.Intent) -> Unit,
    onCollapse: () -> Unit
) {
    val count = countAction(state, onIntent)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(enabled = state.rowCount > 0, onClick = { onIntent(TimerContract.Intent.DecrementRow) }) {
            Icon(Icons.Default.Remove, stringResource(R.string.decrease_row_content_description))
        }
        Text(text = state.knittedRows.toString(), style = MaterialTheme.typography.headlineMedium)
        Button(onClick = { count(TimerContract.Intent.IncrementRow) }) {
            Text(text = "+1", style = MaterialTheme.typography.titleLarge)
        }
        Text(text = formatElapsedTime(state.elapsedTime), style = MaterialTheme.typography.titleMedium)
        IconButton(onClick = onCollapse) {
            Icon(Icons.Default.FullscreenExit, stringResource(R.string.chart_collapse))
        }
    }
}
