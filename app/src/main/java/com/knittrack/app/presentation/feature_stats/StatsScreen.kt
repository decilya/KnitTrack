package com.knittrack.app.presentation.feature_stats

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.knittrack.app.R
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.model.ProjectStatistics
import com.knittrack.app.presentation.common.EmptyStateAction
import com.knittrack.app.presentation.common.EmptyStateView
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Экран статистики проекта.
 *
 * Четыре состояния (в правильном порядке):
 * 1. isLoading → CircularProgressIndicator.
 * 2. error != null → сообщение об ошибке.
 * 3. statistics.days.isEmpty() → EmptyStateView (нет данных).
 * 4. else → темп и остаток, ниже список дней и сессий; нажатие на сессию открывает правку.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    viewModel: StatsViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.errors.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }
    state.edited?.let { SessionEditor(it, viewModel::onAction) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.stats_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        val errorRes = state.errorRes
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            errorRes != null -> {
                EmptyStateView(
                    icon = Icons.Default.Warning,
                    title = stringResource(errorRes),
                    description = stringResource(R.string.error_load_stats_description),
                    action = EmptyStateAction(stringResource(R.string.error_retry)) { viewModel.onAction(StatsContract.Action.Retry) },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                )
            }
            state.statistics.days.isEmpty() -> {
                EmptyStateView(
                    icon = Icons.Default.BarChart,
                    title = stringResource(R.string.no_stats_title),
                    description = stringResource(R.string.no_stats_description),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                )
            }
            else -> DailyStatsList(state.statistics, viewModel::onAction, Modifier.padding(padding))
        }
    }
}

/** Прогноз и дни вязания, сначала новые. Полоса сравнивает время дня с самым долгим днём. */
@Composable
private fun DailyStatsList(
    statistics: ProjectStatistics,
    onAction: (StatsContract.Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val longest = remember(statistics) { statistics.days.maxOf { it.time.seconds }.coerceAtLeast(1L) }
    val dateFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { Forecast(statistics) }
        items(statistics.days, key = { it.day.toEpochDay() }) { stat ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stat.day.format(dateFormat), style = MaterialTheme.typography.titleSmall)
                LinearProgressIndicator(
                    progress = { stat.time.seconds.toFloat() / longest },
                    modifier = Modifier.fillMaxWidth().clearAndSetSemantics { }
                )
                Text(summary(stat.time, stat.rows), style = MaterialTheme.typography.bodyMedium)
                stat.sessions.forEach { session ->
                    SessionRow(session, onClick = { onAction(StatsContract.Action.Edit(session)) })
                }
            }
        }
    }
}

/** Когда начали, сколько вязали и сколько рядов; нажатие открывает правку. */
@Composable
private fun SessionRow(session: Session, onClick: () -> Unit) {
    val timeFormat = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) }
    val start = Instant.ofEpochMilli(session.startTimestamp).atZone(ZoneId.systemDefault()).toLocalTime()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClickLabel = stringResource(R.string.session_edit), onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(start.format(timeFormat), style = MaterialTheme.typography.bodyMedium)
        Text(
            text = summary(session.durationSeconds, session.rowCount),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun summary(time: Duration, rows: RowCount): String = stringResource(
    R.string.stats_day_summary,
    time.seconds / SECONDS_IN_HOUR,
    time.seconds % SECONDS_IN_HOUR / SECONDS_IN_MINUTE,
    rows.value
)

private const val SECONDS_IN_HOUR = 3600L
private const val SECONDS_IN_MINUTE = 60L
