package com.knittrack.app.presentation.feature_card

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knittrack.app.R
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.presentation.feature_card.CraftCardContract.Effect
import com.knittrack.app.presentation.feature_card.CraftCardContract.Intent

/** Карточка вещи: её заполняют до первого ряда и сразу видят, сколько набрать петель и связать рядов. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CraftCardScreen(viewModel: CraftCardViewModel = hiltViewModel(), onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var isLeaving by rememberSaveable { mutableStateOf(false) }
    val leave = { if (state.isChanged) isLeaving = true else onClose() }
    val edit = { change: (CardForm) -> CardForm -> viewModel.onIntent(Intent.Edit(change)) }

    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                Effect.Saved -> onClose()
                is Effect.ShowError -> Toast.makeText(context, effect.messageResId, Toast.LENGTH_SHORT).show()
            }
        }
    }
    BackHandler(enabled = state.isChanged, onBack = leave)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.card_title)) },
                navigationIcon = {
                    IconButton(onClick = leave) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                },
                actions = {
                    TextButton(
                        enabled = state.saved != null && !state.isSaving,
                        onClick = { viewModel.onIntent(Intent.Save) }
                    ) { Text(stringResource(R.string.save)) }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CardFields(state, edit)
        }
    }
    if (isLeaving) {
        UnsavedDialog(
            onSave = {
                isLeaving = false
                viewModel.onIntent(Intent.Save)
            },
            onDiscard = onClose,
            onDismiss = { isLeaving = false }
        )
    }
}

/** Разделы карточки; растяжение и стирка есть только у вязаного, пятка — у вязания спицами. */
@Composable
private fun CardFields(state: CraftCardContract.State, onEdit: EditCard) {
    val form = state.form
    val texts = state.category.cardTexts
    CardField(form.notes.recipient, R.string.card_recipient) { text -> onEdit { it.copy(notes = it.notes.copy(recipient = text)) } }
    CardField(form.notes.size, R.string.card_size) { text -> onEdit { it.copy(notes = it.notes.copy(size = text)) } }
    MaterialsSection(form.materials, texts) { change -> onEdit { it.copy(materials = change(it.materials)) } }
    SwatchSection(state, onEdit)
    if (state.category.isElastic) StretchSection(form.stretch) { text -> onEdit { it.copy(stretch = text) } }
    MultipleSection(form.multiple, hasRibbing = state.category.isElastic) { text -> onEdit { it.copy(multiple = text) } }
    MeasurementsSection(state, onEdit)
    if (state.category == Category.KNITTING) {
        HeelSection(form.heel, state.card.heelPlan()) { heel -> onEdit { it.copy(heel = heel) } }
    }
    CardField(form.notes.remarks, R.string.card_remarks, isSingleLine = false) { text ->
        onEdit { it.copy(notes = it.notes.copy(remarks = text)) }
    }
}

/** Материал, его толщина или размер, цвета и инструмент. */
@Composable
private fun MaterialsSection(materials: MaterialsForm, texts: CraftTexts, onEdit: ((MaterialsForm) -> MaterialsForm) -> Unit) {
    CardField(materials.name, texts.material) { text -> onEdit { it.copy(name = text) } }
    CardField(materials.thickness, texts.thickness) { text -> onEdit { it.copy(thickness = text) } }
    CardField(materials.colors, R.string.card_colors) { text -> onEdit { it.copy(colors = text) } }
    CardField(materials.tool, texts.tool) { text -> onEdit { it.copy(tool = text) } }
}

/** Поле с текстом во всю ширину. */
@Composable
private fun CardField(value: String, label: Int, isSingleLine: Boolean = true, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        singleLine = isSingleLine,
        modifier = Modifier.fillMaxWidth()
    )
}

/** Выход с несохранёнными правками. */
@Composable
private fun UnsavedDialog(onSave: () -> Unit, onDiscard: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.card_unsaved_title)) },
        confirmButton = { TextButton(onClick = onSave) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDiscard) { Text(stringResource(R.string.card_discard)) } }
    )
}
