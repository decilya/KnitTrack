package com.knittrack.app.presentation.feature_stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.KnittingPace
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.model.ProjectStatistics
import java.text.NumberFormat

/** Сколько ещё вязать; если посчитать нельзя — чего для этого не хватает. */
@Composable
internal fun Forecast(statistics: ProjectStatistics) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (statistics.rowsLeft == RowCount.ZERO) {
                Text(stringResource(R.string.forecast_done), style = MaterialTheme.typography.titleMedium)
            } else {
                statistics.timeLeft?.let { Text(timeLeftText(it), style = MaterialTheme.typography.titleMedium) }
                Text(rowsLeftText(statistics.rowsLeft))
            }
            Text(paceText(statistics.pace))
        }
    }
}

@Composable
private fun timeLeftText(time: Duration): String {
    val minutes = time.seconds / SECONDS_IN_MINUTE
    return stringResource(R.string.forecast_time_left, minutes / MINUTES_IN_HOUR, minutes % MINUTES_IN_HOUR)
}

@Composable
private fun rowsLeftText(rows: RowCount?): String =
    if (rows == null) stringResource(R.string.forecast_no_target) else stringResource(R.string.forecast_rows_left, rows.value)

@Composable
private fun paceText(pace: KnittingPace?): String {
    if (pace == null) return stringResource(R.string.forecast_no_pace, KnittingPace.MIN_SESSIONS)
    val format = NumberFormat.getNumberInstance(LocalConfiguration.current.locales[0])
    format.maximumFractionDigits = 1
    return stringResource(R.string.forecast_pace, format.format(pace.rowsPerHour))
}

private const val SECONDS_IN_MINUTE = 60L
private const val MINUTES_IN_HOUR = 60L
