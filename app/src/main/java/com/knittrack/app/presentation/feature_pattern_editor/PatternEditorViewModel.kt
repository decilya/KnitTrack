package com.knittrack.app.presentation.feature_pattern_editor

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knittrack.app.R
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.service.AddSymbolParams
import com.knittrack.app.domain.service.CreatePatternParams
import com.knittrack.app.domain.service.DeleteOperationParams
import com.knittrack.app.domain.service.DeletePatternRowParams
import com.knittrack.app.domain.service.DeleteSymbolParams
import com.knittrack.app.domain.service.ExportPatternPdfParams
import com.knittrack.app.domain.service.ExportPatternSvgParams
import com.knittrack.app.presentation.common.ErrorMapper
import com.knittrack.app.presentation.navigation.PATTERN_ID_ARG
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.OutputStream
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Редактор схемы: собирает State, выполняет правки по одной и ведёт историю отмены
 * ([EditHistoryCommands]). Выделение переживает выгрузку приложения ([SelectionMemory]).
 */
@HiltViewModel
class PatternEditorViewModel @Inject constructor(
    private val patternUseCases: PatternEditorPatternUseCases,
    private val operationUseCases: PatternEditorOperationUseCases,
    private val rowUseCases: PatternEditorRowUseCases,
    private val symbolUseCases: PatternEditorSymbolUseCases,
    private val platformDeps: PatternEditorPlatformDeps
) : ViewModel() {

    private val selectionMemory = SelectionMemory(platformDeps.savedStateHandle)

    private val _state = MutableStateFlow(PatternEditorContract.State(selection = selectionMemory.restore()))
    val state: StateFlow<PatternEditorContract.State> = _state.asStateFlow()

    private val _effect = Channel<PatternEditorContract.Effect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private val historyCommands = EditHistoryCommands(operationUseCases, rowUseCases)

    /** Job активной загрузки — отменяется при повторном loadPattern. */
    private var loadJob: Job? = null
    private var summariesJob: Job? = null

    /** Схема, которую открыли последней; пока она читается, на экране ещё прежняя. */
    private var requestedPatternId: PatternId? = null

    init {
        observePatternSummaries()
        observeSettings()
        platformDeps.savedStateHandle.get<Long>(PATTERN_ID_ARG)?.let { raw ->
            PatternId.createOrNull(raw)?.let { loadPattern(it) }
        }
    }

    /**
     * Единая точка входа для действий UI.
     */
    fun onIntent(intent: PatternEditorContract.Intent) {
        when (intent) {
            is PatternEditorContract.Intent.SelectPattern -> selectPattern(intent.patternId)
            is PatternEditorContract.Intent.Selecting -> select(intent)
            is PatternEditorContract.Intent.AddOperation -> addOperation(intent)
            is PatternEditorContract.Intent.CreatePattern -> createPattern(intent.params)
            is PatternEditorContract.Intent.DeletePattern -> deletePattern(intent.patternId)
            PatternEditorContract.Intent.UndoLastOperation, PatternEditorContract.Intent.RedoOperation -> changeHistory(intent)
            is PatternEditorContract.Intent.ShowEditTutorial -> showEditTutorialManually()
            is PatternEditorContract.Intent.DismissEditTutorial -> dismissEditTutorial()
            is PatternEditorContract.Intent.Retry -> retry()
            is PatternEditorContract.Intent.ExportSvg -> export(intent.open) { pattern, stream ->
                patternUseCases.exportSvg(ExportPatternSvgParams(pattern, stream))
            }
            is PatternEditorContract.Intent.ExportPdf -> export(intent.open) { pattern, stream ->
                patternUseCases.exportPdf(ExportPatternPdfParams(pattern, stream))
            }
            is PatternEditorContract.Intent.Dialog -> _state.update { it.copy(ui = it.ui.after(intent)) }
            is PatternEditorContract.Intent.AddSymbol -> addSymbol(intent)
            is PatternEditorContract.Intent.DeleteSymbol -> deleteSymbol(intent.code)
            is PatternEditorContract.Intent.UpdateOperation -> updateOperation(intent)
            is PatternEditorContract.Intent.DeleteOperationFromDialog -> deleteOperationFromDialog(intent.operation)
            is PatternEditorContract.Intent.UpdateRowNumber -> updateRowNumber(intent)
            is PatternEditorContract.Intent.AddRow -> addRow()
            is PatternEditorContract.Intent.DeleteRow -> deleteRow(intent.rowId)
        }
    }

    private fun observePatternSummaries() {
        summariesJob?.cancel()
        summariesJob = viewModelScope.launch {
            patternUseCases.getAllPatternSummaries(Unit).collect { result ->
                when (result) {
                    is Result.Success -> {
                        _state.update { it.copy(data = it.data.copy(availablePatterns = result.data)) }
                    }
                    is Result.Error -> {
                        Timber.e(result.error.cause, "Failed to load pattern summaries")
                        _state.update { it.copy(data = it.data.copy(errorRes = R.string.pattern_editor_load_error)) }
                    }
                }
            }
        }
    }

    /** Следит за кнопкой «Добавить» в легенде и за тем, показан ли туториал. */
    private fun observeSettings() {
        viewModelScope.launch {
            platformDeps.settingsRepository.legendAddButtonVisibleFlow.collect { visible ->
                _state.update { it.copy(ui = it.ui.copy(showLegendAddButton = visible)) }
            }
        }

        viewModelScope.launch {
            platformDeps.settingsRepository.editTutorialShownFlow.collect { shown ->
                _state.update { it.copy(ui = it.ui.copy(showEditTutorial = !shown || it.ui.tutorialManuallyRequested)) }
            }
        }
    }

    /** Открывает другую схему; отменять правки прежней больше нельзя. */
    private fun selectPattern(patternId: PatternId) {
        _state.update { it.copy(data = it.data.copy(history = EditHistory())) }
        loadPattern(patternId)
    }

    private fun export(open: () -> OutputStream?, write: suspend (Pattern, OutputStream) -> Result<Unit>) {
        val pattern = _state.value.data.pattern ?: return showError(R.string.export_failed)
        viewModelScope.launch {
            val saved = platformDeps.userFiles.use(open) { write(pattern, it) }
            _effect.send(
                when (saved) {
                    is Result.Success -> PatternEditorContract.Effect.ExportSuccess
                    is Result.Error -> PatternEditorContract.Effect.ExportError
                }
            )
        }
    }

    private fun loadPattern(id: PatternId) {
        loadJob?.cancel()
        requestedPatternId = id
        _state.update { it.copy(data = it.data.copy(isLoading = true, errorRes = null)) }
        loadJob = viewModelScope.launch {
            when (val result = patternUseCases.getPatternById(id)) {
                is Result.Success -> {
                    platformDeps.savedStateHandle[PATTERN_ID_ARG] = id.value
                    _state.update {
                        it.copy(data = it.data.copy(
                            pattern = result.data,
                            currentPatternId = id,
                            isLoading = false
                        ))
                    }
                }
                is Result.Error -> {
                    Timber.e(result.error.cause, "Failed to load pattern id=%d", id.value)
                    requestedPatternId = _state.value.data.currentPatternId
                    _state.update {
                        it.copy(data = it.data.copy(isLoading = false, errorRes = R.string.pattern_editor_load_error))
                    }
                }
            }
        }
    }

    private fun select(intent: PatternEditorContract.Intent.Selecting) {
        _state.update { it.copy(selection = it.selection.after(intent)) }
        selectionMemory.save(_state.value.selection)
    }

    /** Одна правка за раз; сбой пишет в журнал как [failureMessage] и показывает пользователю. */
    private fun <T> executeWithSaving(
        failureMessage: String,
        block: suspend () -> Result<T>,
        onSuccess: suspend (T) -> Unit
    ) {
        if (_state.value.data.isSaving) return
        _state.update { it.copy(data = it.data.copy(isSaving = true)) }
        viewModelScope.launch {
            try {
                when (val result = block()) {
                    is Result.Success -> onSuccess(result.data)
                    is Result.Error -> {
                        Timber.e(result.error.cause, failureMessage)
                        showError(result.error)
                    }
                }
            } finally {
                _state.update { it.copy(data = it.data.copy(isSaving = false)) }
            }
        }
    }

    private fun createPattern(params: CreatePatternParams) {
        executeWithSaving("Failed to create pattern", { patternUseCases.createPattern(params) }) { id ->
            _state.update { it.copy(data = it.data.copy(history = EditHistory())) }
            loadPattern(id)
        }
    }

    /** Удаляет схему из списка; сам список обновится из базы. */
    private fun deletePattern(id: PatternId) =
        executeWithSaving("Failed to delete pattern", { patternUseCases.deletePattern(id) }) {}

    /** Повторная попытка после ошибки загрузки. */
    private fun retry() {
        _state.update { it.copy(data = it.data.copy(errorRes = null)) }
        observePatternSummaries()
        val current = _state.value.data.currentPatternId
            ?: platformDeps.savedStateHandle.get<Long>(PATTERN_ID_ARG)?.let { PatternId.createOrNull(it) }
            ?: return
        loadPattern(current)
    }

    private fun addOperation(intent: PatternEditorContract.Intent.AddOperation) {
        val context = resolveAddContext(_state.value, intent)
            ?: return showError(R.string.pattern_editor_add_error)
        runHistory(historyCommands.add(context))
    }

    private fun changeHistory(intent: PatternEditorContract.Intent) {
        val data = _state.value.data
        val action = if (intent == PatternEditorContract.Intent.RedoOperation) {
            historyCommands.redo(data)
        } else {
            historyCommands.undo(data)
        }
        action?.let(::runHistory)
    }

    private fun runHistory(action: HistoryAction) {
        executeWithSaving("Failed to change operation history", action) { step ->
            showEdited(step.patternId, step.update)
        }
    }

    /** После правки обновляет историю и перечитывает схему, если за это время не открыли другую. */
    private fun showEdited(patternId: PatternId, change: (EditHistory) -> EditHistory = { it }) {
        if (patternId != requestedPatternId) return
        _state.update { it.copy(data = it.data.copy(history = change(it.data.history))) }
        loadPattern(patternId)
    }

    private fun updateOperation(intent: PatternEditorContract.Intent.UpdateOperation) {
        val context = resolveUpdateContext(_state.value, intent)
            ?: return showError(R.string.pattern_editor_operation_not_found)
        executeWithSaving("Failed to update operation", { operationUseCases.updatePatternOperation(context.params) }) { updated ->
            _state.update { it.copy(ui = it.ui.copy(editingOperation = null)) }
            showEdited(context.patternId) { it.replace(updated) }
        }
    }

    private fun deleteOperationFromDialog(operation: PatternOperation) {
        val patternId = _state.value.data.currentPatternId ?: return
        val params = DeleteOperationParams(operation.patternRowId, operation.columnStart)
        executeWithSaving("Failed to delete operation", { operationUseCases.deleteOperation(params) }) {
            _state.update { it.copy(ui = it.ui.copy(editingOperation = null)) }
            showEdited(patternId) { it.forget(operation) }
        }
    }

    private fun updateRowNumber(intent: PatternEditorContract.Intent.UpdateRowNumber) {
        val pattern = _state.value.data.pattern
        val from = pattern?.content?.findRowById(intent.rowId)?.rowNumber
        _state.update { it.copy(ui = it.ui.copy(editingRow = null)) }
        if (pattern != null && from != null && from != intent.newRowNumber) {
            val move = EditorChange.RowMoved(intent.rowId, from, intent.newRowNumber)
            runHistory(historyCommands.move(pattern.id, move))
        }
    }

    private fun deleteRow(rowId: PatternRowId) {
        val patternId = _state.value.data.currentPatternId ?: return
        val params = DeletePatternRowParams(patternId, rowId)
        executeWithSaving("Failed to delete row", { rowUseCases.deletePatternRow(params) }) {
            _state.update { it.copy(ui = it.ui.copy(editingRow = null)) }
            showEdited(patternId) { it.forgetRow(rowId) }
        }
    }

    private fun addRow() {
        val patternId = _state.value.data.currentPatternId ?: return
        executeWithSaving("Failed to add row", { rowUseCases.addPatternRow(patternId) }) { showEdited(patternId) }
    }

    private fun addSymbol(intent: PatternEditorContract.Intent.AddSymbol) {
        val patternId = _state.value.data.currentPatternId ?: return
        val params = AddSymbolParams(
            patternId = patternId,
            displayName = intent.displayName,
            textGlyph = intent.textGlyph,
            defaultColumnSpan = intent.defaultColumnSpan
        )
        executeWithSaving("Failed to add symbol", { symbolUseCases.addSymbol(params) }) { showEdited(patternId) }
    }

    private fun deleteSymbol(code: String) {
        val patternId = _state.value.data.currentPatternId ?: return
        val params = DeleteSymbolParams(patternId = patternId, code = code)
        executeWithSaving("Failed to delete symbol", { symbolUseCases.deleteSymbol(params) }) { showEdited(patternId) }
    }

    private fun showError(@StringRes res: Int) {
        viewModelScope.launch { _effect.send(PatternEditorContract.Effect.ShowError(res)) }
    }

    private fun showError(error: AppError) {
        viewModelScope.launch { _effect.send(PatternEditorContract.Effect.ShowError(ErrorMapper.map(error.code))) }
    }

    /** Открывает туториал из меню; настройка «уже показан» такой показ не закрывает. */
    private fun showEditTutorialManually() {
        _state.update { it.copy(ui = it.ui.copy(showEditTutorial = true, tutorialManuallyRequested = true)) }
    }

    /** Закрывает туториал насовсем; если это не записалось — до конца сеанса. */
    private fun dismissEditTutorial() {
        _state.update { it.copy(ui = it.ui.copy(showEditTutorial = false, tutorialManuallyRequested = false)) }
        viewModelScope.launch {
            platformDeps.settingsRepository.setEditTutorialShown(true)
        }
    }
}
