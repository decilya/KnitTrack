package com.knittrack.app.presentation.feature_add_project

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
    onProjectSaved: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is AddProjectContract.Effect.ProjectSaved -> onProjectSaved()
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
            OutlinedTextField(
                value = state.projectName,
                onValueChange = { viewModel.onIntent(AddProjectContract.Intent.UpdateName(it)) },
                label = { Text(stringResource(R.string.project_name)) },
                modifier = Modifier.fillMaxWidth(),
                isError = state.nameError != null,
                supportingText = state.nameError?.let { { Text(stringResource(it)) } }
            )
            
            // Выбор категории
            var expanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded }
            ) {
                OutlinedTextField(
                    value = state.selectedCategory?.let { stringResource(it.labelRes) }.orEmpty(),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.category)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    isError = state.categoryError != null,
                    supportingText = state.categoryError?.let { { Text(stringResource(it)) } }
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    state.categories.forEach { category ->
                        DropdownMenuItem(
                            text = { Text(stringResource(category.labelRes)) },
                            onClick = {
                                viewModel.onIntent(AddProjectContract.Intent.SelectCategory(category))
                                expanded = false
                            }
                        )
                    }
                }
            }
            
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
            
            Button(
                onClick = { viewModel.onIntent(AddProjectContract.Intent.SaveProject) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSaving && state.projectName.isNotBlank() && state.selectedCategory != null && state.targetRowCountError == null
            ) {
                Text(stringResource(R.string.save))
            }
        }
    }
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
