package com.knittrack.app.presentation.feature_stats

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.knittrack.app.R
import com.knittrack.app.domain.entity.DailyStat
import com.knittrack.app.presentation.common.EmptyStateAction
import com.knittrack.app.presentation.common.EmptyStateView
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Экран статистики проекта.
 *
 * Четыре состояния (в правильном порядке):
 * 1. isLoading → CircularProgressIndicator.
 * 2. error != null → сообщение об ошибке.
 * 3. dailyStats.isEmpty() → EmptyStateView (нет данных).
 * 4. else → список дней со временем и рядами.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    viewModel: StatsViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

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
            state.dailyStats.isEmpty() -> {
                EmptyStateView(
                    icon = Icons.Default.BarChart,
                    title = stringResource(R.string.no_stats_title),
                    description = stringResource(R.string.no_stats_description),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                )
            }
            else -> DailyStatsList(state.dailyStats, Modifier.padding(padding))
        }
    }
}

/** Дни вязания, сначала новые. Полоса сравнивает время дня с самым долгим днём. */
@Composable
private fun DailyStatsList(dailyStats: List<DailyStat>, modifier: Modifier = Modifier) {
    val longest = remember(dailyStats) { dailyStats.maxOf { it.time.seconds }.coerceAtLeast(1L) }
    val dateFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(dailyStats, key = { it.day.toEpochDay() }) { stat ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stat.day.format(dateFormat), style = MaterialTheme.typography.titleSmall)
                LinearProgressIndicator(
                    progress = { stat.time.seconds.toFloat() / longest },
                    modifier = Modifier.fillMaxWidth().clearAndSetSemantics { }
                )
                Text(
                    text = stringResource(
                        R.string.stats_day_summary,
                        stat.time.seconds / SECONDS_IN_HOUR,
                        stat.time.seconds % SECONDS_IN_HOUR / SECONDS_IN_MINUTE,
                        stat.rows.value
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private const val SECONDS_IN_HOUR = 3600L
private const val SECONDS_IN_MINUTE = 60L
