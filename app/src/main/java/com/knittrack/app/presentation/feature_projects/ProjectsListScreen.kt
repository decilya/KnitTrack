package com.knittrack.app.presentation.feature_projects

import com.knittrack.app.domain.entity.ProjectId
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.knittrack.app.R
import com.knittrack.app.presentation.common.EmptyStateAction
import com.knittrack.app.presentation.common.EmptyStateView

/**
 * Переходы со списка проектов. Отдельный тип, чтобы сигнатура экрана
 * не превысила порог LongParameterList.
 */
class ProjectsListNavigator(
    val onAdd: (ProjectsContract.AddMode) -> Unit,
    val onTimer: (Long) -> Unit,
    val onStats: (Long) -> Unit,
    val onSettings: () -> Unit,
    val onPatternEditor: (Long) -> Unit
)

/**
 * Экран списка проектов.
 *
 * Состояния:
 * 1. isLoading → CircularProgressIndicator.
 * 2. projects.isEmpty() → EmptyStateView с кнопкой «Добавить».
 * 3. else → LazyColumn с карточками проектов.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ProjectsListScreen(
    navigator: ProjectsListNavigator,
    viewModel: ProjectsListViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is ProjectsContract.Effect.ShowError ->
                    Toast.makeText(context, context.getString(effect.messageResId), Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = {
                        navigator.onSettings()
                    }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.settings)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            var addMenu by remember { mutableStateOf(false) }
            Box {
                FloatingActionButton(
                    onClick = {
                        addMenu = true
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.add_project)
                    )
                }
                DropdownMenu(
                    expanded = addMenu,
                    onDismissRequest = { addMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.add_mode_project)) },
                        onClick = {
                            addMenu = false
                            navigator.onAdd(ProjectsContract.AddMode.PROJECT)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.add_mode_pattern)) },
                        onClick = {
                            addMenu = false
                            navigator.onAdd(ProjectsContract.AddMode.PATTERN)
                        }
                    )
                }
            }
        }
    ) { paddingValues ->
        val errorRes = state.errorRes
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            errorRes != null -> {
                EmptyStateView(
                    icon = Icons.Default.Warning,
                    title = stringResource(errorRes),
                    description = stringResource(R.string.error_load_projects_description),
                    action = EmptyStateAction(stringResource(R.string.error_retry)) { viewModel.onAction(ProjectsContract.Action.Retry) },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                )
            }
            state.projects.isEmpty() -> {
                EmptyStateView(
                    icon = Icons.Default.Inbox,
                    title = stringResource(R.string.no_projects_yet),
                    description = stringResource(R.string.no_projects_description),
                    action = EmptyStateAction(stringResource(R.string.add_project)) { navigator.onAdd(ProjectsContract.AddMode.PROJECT) },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.projects, key = { it.id }) { projectUi ->
                        ProjectCard(
                            project = projectUi,
                            modifier = Modifier.animateItemPlacement(),
                            patterns = state.patterns,
                            navigator = navigator,
                            onAttach = { patternId ->
                                viewModel.onAction(
                                    ProjectsContract.Action.AttachPattern(ProjectId.create(projectUi.id), patternId)
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
