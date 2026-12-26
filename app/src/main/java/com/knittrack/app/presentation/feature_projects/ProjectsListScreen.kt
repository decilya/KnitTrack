package com.knittrack.app.presentation.feature_projects

import com.knittrack.app.presentation.common.DeleteDialog
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.knittrack.app.R
import com.knittrack.app.presentation.common.EmptyStateAction
import com.knittrack.app.presentation.common.EmptyStateView

/** Куда можно уйти со списка проектов. */
sealed interface ProjectsDestination {
    /** Создание проекта. */
    data object NewProject : ProjectsDestination

    /** Список схем. */
    data object Patterns : ProjectsDestination

    /** Настройки. */
    data object Settings : ProjectsDestination

    /** Счётчик проекта. */
    data class Counter(val projectId: Long) : ProjectsDestination

    /** Статистика проекта. */
    data class Stats(val projectId: Long) : ProjectsDestination

    /** Карточка вещи. */
    data class Card(val projectId: Long) : ProjectsDestination

    /** Правка проекта. */
    data class EditProject(val projectId: Long) : ProjectsDestination

    /** Редактор схемы. */
    data class PatternEditor(val patternId: Long) : ProjectsDestination
}

/**
 * Экран списка проектов.
 *
 * Состояния:
 * 1. isLoading → CircularProgressIndicator.
 * 2. projects.isEmpty() → EmptyStateView с кнопкой «Добавить».
 * 3. else → LazyColumn с карточками проектов.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsListScreen(
    onNavigate: (ProjectsDestination) -> Unit,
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
                        onNavigate(ProjectsDestination.Settings)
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
                            onNavigate(ProjectsDestination.NewProject)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.add_mode_pattern)) },
                        onClick = {
                            addMenu = false
                            onNavigate(ProjectsDestination.Patterns)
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
                    action = EmptyStateAction(stringResource(R.string.add_project)) { onNavigate(ProjectsDestination.NewProject) },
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
                            modifier = Modifier.animateItem(),
                            patterns = state.patterns,
                            onNavigate = onNavigate,
                            onAction = viewModel::onAction
                        )
                    }
                }
            }
        }
    }
    state.deletion?.let { ProjectDeletionDialog(it, viewModel::onAction) }
}

/** Спрашивает подтверждение и называет число сессий, которые пропадут. */
@Composable
private fun ProjectDeletionDialog(
    deletion: ProjectsContract.ProjectDeletion,
    onAction: (ProjectsContract.Action) -> Unit
) {
    DeleteDialog(
        title = stringResource(R.string.project_delete_title, deletion.project.title()),
        text = if (deletion.sessionCount == 0) {
            stringResource(R.string.project_delete_empty)
        } else {
            pluralStringResource(R.plurals.project_delete_sessions, deletion.sessionCount, deletion.sessionCount)
        },
        onConfirm = { onAction(ProjectsContract.Action.ConfirmDeletion) },
        onDismiss = { onAction(ProjectsContract.Action.CancelDeletion) }
    )
}
