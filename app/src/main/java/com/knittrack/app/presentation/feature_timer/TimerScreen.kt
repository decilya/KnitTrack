package com.knittrack.app.presentation.feature_timer

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knittrack.app.R
import com.knittrack.app.core.common.formatElapsedTime
import com.knittrack.app.domain.service.TimerState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

/**
 * Экран счётчика: схема проекта с текущим рядом, ряды проекта, время и сессия.
 *
 * «+1» и «−» двигают сразу и счётчик, и ряд схемы, если она привязана.
 */
@Composable
fun TimerScreen(
    viewModel: TimerViewModel = hiltViewModel(),
    permissionViewModel: PermissionViewModel = hiltViewModel(),
    onNavigateToProjects: () -> Unit = {},
    onNavigateToPatternEditor: (Long) -> Unit = {},
    onNavigateToCard: (Long) -> Unit = {}
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Системный диалог запроса POST_NOTIFICATIONS (Android 13+). Таймер идёт после любого ответа:
    // запущенный раньше, он показал бы уведомление до разрешения, и система бы его отбросила.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { viewModel.onIntent(TimerContract.Intent.Start) }

    TimerEffects(viewModel.effect, onNavigateToProjects)
    // Схему могли изменить в редакторе, пока экран был закрыт.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(TimerContract.Intent.RefreshChart)
        onPauseOrDispose { }
    }

    state.doubtfulTime?.let { ForgottenTimerDialog(it, viewModel::onIntent) }
    val chart = state.chart?.takeIf { it.content.rows.isNotEmpty() }
    var isChartExpanded by rememberSaveable { mutableStateOf(false) }
    val screen = if (state.keepScreenOn) Modifier.keepScreenOn() else Modifier
    if (chart != null && isChartExpanded) {
        Box(screen) { ExpandedChart(chart, state, viewModel::onIntent, onCollapse = { isChartExpanded = false }) }
        return
    }
    Scaffold(
        modifier = screen,
        topBar = {
            TimerTopBar(
                state = state,
                onNavigateBack = onNavigateToProjects,
                onNavigateToPatternEditor = onNavigateToPatternEditor,
                onNavigateToCard = onNavigateToCard,
                onExpandChart = if (chart != null) ({ isChartExpanded = true }) else null
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (state.projects.isEmpty()) NoProjects(onNavigateToProjects)
            chart?.let { ProjectChart(it, state.currentRow) }
            RowCounter(state, viewModel::onIntent)
            Text(text = formatElapsedTime(state.elapsedTime), style = MaterialTheme.typography.displaySmall)
            SessionControls(
                state = state,
                onStart = {
                    if (permissionViewModel.isGranted()) {
                        viewModel.onIntent(TimerContract.Intent.Start)
                    } else {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onIntent = viewModel::onIntent
            )
        }
    }
}

/** Выполняет одноразовые события: переход и сообщения. */
@Composable
private fun TimerEffects(effects: Flow<TimerContract.Effect>, onNavigateToProjects: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    LaunchedEffect(Unit) {
        effects.collectLatest { effect ->
            when (effect) {
                is TimerContract.Effect.NavigateToProjects -> onNavigateToProjects()
                is TimerContract.Effect.SessionSaved ->
                    Toast.makeText(context, R.string.session_saved, Toast.LENGTH_SHORT).show()
                is TimerContract.Effect.RequestReview -> activity?.let { requestPlayReview(it) }
                is TimerContract.Effect.ShowError ->
                    Toast.makeText(context, effect.messageResId, Toast.LENGTH_SHORT).show()
            }
        }
    }
}

/** Название проекта, «назад», схема на весь экран и её правка. [onExpandChart] равен null, если схемы нет. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimerTopBar(
    state: TimerContract.State,
    onNavigateBack: () -> Unit,
    onNavigateToPatternEditor: (Long) -> Unit,
    onNavigateToCard: (Long) -> Unit,
    onExpandChart: (() -> Unit)?
) {
    TopAppBar(
        title = {
            Text(
                text = state.project?.name?.value ?: stringResource(R.string.select_project),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
            }
        },
        actions = {
            if (onExpandChart != null) {
                IconButton(onClick = onExpandChart) {
                    Icon(Icons.Default.Fullscreen, stringResource(R.string.chart_expand))
                }
            }
            state.project?.let { project ->
                IconButton(onClick = { onNavigateToCard(project.id.value) }) {
                    Icon(Icons.Default.Straighten, stringResource(R.string.card_title))
                }
            }
            state.project?.progress?.patternId?.let { patternId ->
                IconButton(onClick = { onNavigateToPatternEditor(patternId.value) }) {
                    Icon(Icons.Default.Edit, stringResource(R.string.pattern_editor_open))
                }
            }
        }
    )
}

/** Проектов нет: предлагает их создать. */
@Composable
private fun NoProjects(onNavigateToProjects: () -> Unit) {
    Text(text = stringResource(R.string.no_projects_available), color = MaterialTheme.colorScheme.error)
    TextButton(onClick = onNavigateToProjects) {
        Text(stringResource(R.string.open_projects_list))
    }
}

/** Запуск, пауза, сброс и сохранение сессии. */
@Composable
private fun SessionControls(
    state: TimerContract.State,
    onStart: () -> Unit,
    onIntent: (TimerContract.Intent) -> Unit
) {
    val isRunning = state.status == TimerState.RUNNING
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        if (isRunning) {
            Button(onClick = { onIntent(TimerContract.Intent.Pause) }) { Text(stringResource(R.string.pause)) }
        } else {
            Button(onClick = onStart) { Text(stringResource(R.string.start)) }
        }
        Button(onClick = { onIntent(TimerContract.Intent.Reset) }) { Text(stringResource(R.string.reset)) }
        if (!isRunning && state.hasSession) {
            Button(enabled = !state.isSaving, onClick = { onIntent(TimerContract.Intent.SaveSession) }) {
                Text(stringResource(R.string.save_session))
            }
        }
    }
}
