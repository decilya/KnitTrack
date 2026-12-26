package com.knittrack.app.presentation.feature_projects

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.model.PatternSummary
import com.knittrack.app.presentation.common.PatternPickerDialog

/**
 * Карточка проекта: тап открывает счётчик, меню — схему проекта.
 *
 * @param patterns Схемы, которые можно привязать.
 * @param onAttach Выбор схемы; null — отвязать.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ProjectCard(
    project: ProjectsContract.ProjectUiModel,
    patterns: List<PatternSummary>,
    navigator: ProjectsListNavigator,
    onAttach: (PatternId?) -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var choosingPattern by remember { mutableStateOf(false) }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { navigator.onTimer(project.id) },
                onLongClick = { menuExpanded = true }
            )
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ProjectSummary(project, Modifier.weight(1f))
            IconButton(onClick = { navigator.onStats(project.id) }) {
                Icon(Icons.Default.Assessment, contentDescription = stringResource(R.string.action_stats))
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.project_menu))
                }
                ProjectMenu(
                    expanded = menuExpanded,
                    onDismiss = { menuExpanded = false },
                    onChoosePattern = { choosingPattern = true },
                    onOpenPattern = project.patternId?.let { id -> { navigator.onPatternEditor(id) } }
                )
            }
        }
    }
    if (choosingPattern) {
        PatternPickerDialog(
            patterns = patterns,
            selected = project.patternId?.let(PatternId::createOrNull),
            onSelect = {
                choosingPattern = false
                onAttach(it)
            },
            onDismiss = { choosingPattern = false }
        )
    }
}

/** Меню карточки. [onOpenPattern] равен null, если схемы у проекта нет. */
@Composable
private fun ProjectMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onChoosePattern: () -> Unit,
    onOpenPattern: (() -> Unit)?
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.pattern_choose)) },
            onClick = {
                onDismiss()
                onChoosePattern()
            }
        )
        if (onOpenPattern != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.pattern_editor_open)) },
                onClick = {
                    onDismiss()
                    onOpenPattern()
                }
            )
        }
    }
}

/** Название, категория, схема и сколько связано. */
@Composable
private fun ProjectSummary(project: ProjectsContract.ProjectUiModel, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            text = if (project.isUntitled) stringResource(R.string.project_untitled) else project.name,
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = stringResource(project.categoryRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (project.patternName != null) {
            Text(
                text = stringResource(R.string.project_pattern, project.patternName),
                style = MaterialTheme.typography.bodySmall
            )
        }
        RowsProgress(project.totalRows, project.targetRowCount)
    }
}

@Composable
private fun RowsProgress(rows: Int, target: Int?) {
    if (target != null && target > 0) {
        Text(
            text = stringResource(R.string.project_rows_progress, rows, target),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp)
        )
        LinearProgressIndicator(
            progress = { (rows.toFloat() / target).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
        )
    } else if (rows > 0) {
        Text(
            text = stringResource(R.string.project_rows_count, rows),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}
