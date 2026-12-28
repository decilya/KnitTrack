package com.knittrack.app.presentation.feature_projects

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knittrack.app.R
import com.knittrack.app.presentation.common.DeleteDialog
import com.knittrack.app.presentation.common.EmptyStateAction
import com.knittrack.app.presentation.common.EmptyStateView
import com.knittrack.app.presentation.common.LoadingView
import com.knittrack.app.presentation.common.projectTitle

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

/** Список проектов: загрузка, ошибка, приглашение создать первый или карточки. */
@Composable
fun ProjectsListScreen(
    onNavigate: (ProjectsDestination) -> Unit,
    viewModel: ProjectsListViewModel = hiltViewModel(),
    languageViewModel: LanguageViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val language by languageViewModel.current.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is ProjectsContract.Effect.ShowError ->
                    Toast.makeText(context, effect.messageResId, Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        languageViewModel.failures.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    Scaffold(
        topBar = {
            ProjectsTopBar(onOpenSettings = { onNavigate(ProjectsDestination.Settings) }) {
                language?.let { LanguageMenu(languageViewModel.languages, it, languageViewModel::choose) }
            }
        },
        floatingActionButton = { AddButton(onNavigate) }
    ) { padding ->
        ProjectsContent(state, onNavigate, viewModel::onAction, Modifier.fillMaxSize().padding(padding))
    }
    state.deletion?.let { ProjectDeletionDialog(it, viewModel::onAction) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProjectsTopBar(onOpenSettings: () -> Unit, languageMenu: @Composable () -> Unit) {
    TopAppBar(
        title = { Text(stringResource(R.string.app_name)) },
        actions = {
            languageMenu()
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings))
            }
        }
    )
}

/** Кнопка «+»: новый проект или схемы. */
@Composable
private fun AddButton(onNavigate: (ProjectsDestination) -> Unit) {
    var isMenuOpen by remember { mutableStateOf(false) }
    Box {
        FloatingActionButton(onClick = { isMenuOpen = true }) {
            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_project))
        }
        DropdownMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
            listOf(
                R.string.add_mode_project to ProjectsDestination.NewProject,
                R.string.add_mode_pattern to ProjectsDestination.Patterns
            ).forEach { (label, destination) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    onClick = {
                        isMenuOpen = false
                        onNavigate(destination)
                    }
                )
            }
        }
    }
}

@Composable
private fun ProjectsContent(
    state: ProjectsContract.State,
    onNavigate: (ProjectsDestination) -> Unit,
    onAction: (ProjectsContract.Action) -> Unit,
    modifier: Modifier
) {
    val errorRes = state.errorRes
    when {
        state.isLoading -> LoadingView(modifier)
        errorRes != null -> EmptyStateView(
            icon = Icons.Default.Warning,
            title = stringResource(errorRes),
            description = stringResource(R.string.error_load_projects_description),
            action = EmptyStateAction(stringResource(R.string.error_retry)) { onAction(ProjectsContract.Action.Retry) },
            modifier = modifier
        )
        state.projects.isEmpty() -> EmptyStateView(
            icon = Icons.Default.Inbox,
            title = stringResource(R.string.no_projects_yet),
            description = stringResource(R.string.no_projects_description),
            action = EmptyStateAction(stringResource(R.string.add_project)) {
                onNavigate(ProjectsDestination.NewProject)
            },
            modifier = modifier
        )
        else -> LazyColumn(
            modifier = modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.projects, key = { it.id }) { project ->
                ProjectCard(
                    project = project,
                    modifier = Modifier.animateItem(),
                    patterns = state.patterns,
                    onNavigate = onNavigate,
                    onAction = onAction
                )
            }
        }
    }
}

/** Спрашивает подтверждение и называет число сессий, которые пропадут. */
@Composable
private fun ProjectDeletionDialog(
    deletion: ProjectsContract.ProjectDeletion,
    onAction: (ProjectsContract.Action) -> Unit
) {
    DeleteDialog(
        title = stringResource(R.string.project_delete_title, projectTitle(deletion.project.name)),
        text = if (deletion.sessionCount == 0) {
            stringResource(R.string.project_delete_empty)
        } else {
            pluralStringResource(R.plurals.project_delete_sessions, deletion.sessionCount, deletion.sessionCount)
        },
        onConfirm = { onAction(ProjectsContract.Action.ConfirmDeletion) },
        onDismiss = { onAction(ProjectsContract.Action.CancelDeletion) }
    )
}
