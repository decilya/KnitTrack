package com.knittrack.app.presentation.feature_add_project

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.FlowRow
import com.knittrack.app.presentation.common.PatternPickerDialog
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.knittrack.app.presentation.common.labelRes
import com.knittrack.app.R
import kotlinx.coroutines.flow.collectLatest

/** Форма проекта: создание и правка. Схему после создания меняют на карточке. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddProjectScreen(
    viewModel: AddProjectViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit,
    onProjectCreated: (projectId: Long, fillCard: Boolean) -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is AddProjectContract.Effect.ProjectUpdated -> onNavigateBack()
                is AddProjectContract.Effect.ProjectCreated ->
                    onProjectCreated(effect.projectId.value, effect.fillCard)
                is AddProjectContract.Effect.ShowError ->
                    Toast.makeText(context, context.getString(effect.messageResId), Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (state.isEditing) R.string.project_edit else R.string.add_project)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CraftPicker(state, viewModel::onIntent)

            OutlinedTextField(
                value = state.projectName,
                onValueChange = { viewModel.onIntent(AddProjectContract.Intent.UpdateName(it)) },
                label = { Text(stringResource(R.string.project_name)) },
                modifier = Modifier.fillMaxWidth(),
                isError = state.nameError != null,
                supportingText = state.nameError?.let { { Text(stringResource(it)) } }
            )

            OutlinedTextField(
                value = state.targetRowCount?.toString().orEmpty(),
                onValueChange = { input ->
                    if (input.isBlank()) {
                        viewModel.onIntent(AddProjectContract.Intent.UpdateTargetRowCount(null))
                    } else {
                        input.toIntOrNull()?.let {
                            viewModel.onIntent(AddProjectContract.Intent.UpdateTargetRowCount(it))
                        }
                    }
                },
                label = { Text(stringResource(R.string.target_row_count)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                isError = state.targetRowCountError != null,
                supportingText = state.targetRowCountError?.let { { Text(stringResource(it)) } }
            )
            
            if (!state.isEditing) PatternField(state, viewModel::onIntent)

            Spacer(modifier = Modifier.height(16.dp))
            
            SaveButtons(state, viewModel::onIntent)
        }
    }
}

/** Первый вопрос проекта: от вида работы зависит, что спросит карточка вещи. */
@Composable
private fun CraftPicker(state: AddProjectContract.State, onIntent: (AddProjectContract.Intent) -> Unit) {
    Column {
        Text(stringResource(R.string.project_craft), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.categories.forEach { category ->
                FilterChip(
                    selected = category == state.selectedCategory,
                    onClick = { onIntent(AddProjectContract.Intent.SelectCategory(category)) },
                    label = { Text(stringResource(category.labelRes)) }
                )
            }
        }
        state.categoryError?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
    }
}

/** Сохранить, а новый проект — ещё и сразу перейти к карточке вещи. */
@Composable
private fun SaveButtons(state: AddProjectContract.State, onIntent: (AddProjectContract.Intent) -> Unit) {
    val isReady = !state.isSaving && state.projectName.isNotBlank() &&
        state.selectedCategory != null && state.targetRowCountError == null
    if (!state.isEditing) {
        Button(
            onClick = { onIntent(AddProjectContract.Intent.SaveAndFillCard) },
            modifier = Modifier.fillMaxWidth(),
            enabled = isReady
        ) { Text(stringResource(R.string.project_save_and_card)) }
    }
    OutlinedButton(
        onClick = { onIntent(AddProjectContract.Intent.SaveProject) },
        modifier = Modifier.fillMaxWidth(),
        enabled = isReady
    ) { Text(stringResource(R.string.save)) }
}

/** Кнопка со схемой проекта; по нажатию открывает выбор. */
@Composable
private fun PatternField(state: AddProjectContract.State, onIntent: (AddProjectContract.Intent) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    val chosen = state.patterns.firstOrNull { it.id == state.patternId }
    OutlinedButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth()) {
        Text(
            chosen?.let { stringResource(R.string.project_pattern, it.name.value) }
                ?: stringResource(R.string.pattern_choose)
        )
    }
    if (choosing) {
        PatternPickerDialog(
            patterns = state.patterns,
            selected = state.patternId,
            onSelect = {
                choosing = false
                onIntent(AddProjectContract.Intent.SelectPattern(it))
            },
            onDismiss = { choosing = false }
        )
    }
}
