package com.knittrack.app.presentation.feature_pattern_editor

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knittrack.app.R
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import java.io.OutputStream
import com.knittrack.app.presentation.common.consume
import com.knittrack.app.domain.service.ExportPatternSvgParams
import com.knittrack.app.domain.service.ExportPatternPdfParams
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.service.CreatePatternParams
import com.knittrack.app.domain.service.DeleteOperationParams
import com.knittrack.app.domain.service.DeletePatternRowParams
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import com.knittrack.app.domain.service.AddSymbolParams
import com.knittrack.app.domain.service.DeleteSymbolParams

/**
 * ViewModel экрана Pattern Editor (7f-B, расширен 7f-D-6/7, декомпозиция P1-A 02.11.2026).
 *
 * UseCase разбиты на 4 группы по причине изменения (SRP, P1-A):
 * - [PatternEditorPatternUseCases] — жизненный цикл Pattern (read + create).
 * - [PatternEditorOperationUseCases] — операции в рядах (add/update/delete).
 * - [PatternEditorRowUseCases] — ряды (update rowNumber, delete).
 * - [PatternEditorSymbolUseCases] — легенда (add/delete CUSTOM).
 *
 * [PatternEditorPlatformDeps] — платформенные зависимости
 * (DataStore + SavedStateHandle).
 *
 * 5 параметров (< порога Detekt LongParameterList = 6) — @Suppress("LongParameterList")
 * не нужен. Domain не меняется.
 */
@HiltViewModel
class PatternEditorViewModel @Inject constructor(
    private val patternUseCases: PatternEditorPatternUseCases,
    private val operationUseCases: PatternEditorOperationUseCases,
    private val rowUseCases: PatternEditorRowUseCases,
    private val symbolUseCases: PatternEditorSymbolUseCases,
    private val platformDeps: PatternEditorPlatformDeps
) : ViewModel() {

    private val _state = MutableStateFlow(
        PatternEditorContract.State(
            selection = PatternEditorContract.SelectionState(
                selectedRowId = platformDeps.savedStateHandle.get<Long>(KEY_SELECTED_ROW_ID)
                    ?.let { PatternRowId.createOrNull(it) },
                selectedColumn = platformDeps.savedStateHandle.get<Int>(KEY_SELECTED_COLUMN)
                    ?.let { ColumnStart.createOrNull(it) },
                selectedSymbolCode = platformDeps.savedStateHandle.get<String>(KEY_SELECTED_SYMBOL),
                isStickyMode = platformDeps.savedStateHandle.get<Boolean>(KEY_IS_STICKY_MODE) ?: true
            )
        )
    )
    val state: StateFlow<PatternEditorContract.State> = _state.asStateFlow()

    private val _effect = Channel<PatternEditorContract.Effect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private val historyCommands = EditHistoryCommands(operationUseCases, rowUseCases)

    /** Job активной загрузки — отменяется при повторном loadPattern. */
    private var loadJob: Job? = null
    private var summariesJob: Job? = null

    init {
        observePatternSummaries()
        observeLegendAddButtonSetting()
        platformDeps.savedStateHandle.get<Long>(KEY_PATTERN_ID)?.let { raw ->
            PatternId.createOrNull(raw)?.let { loadPattern(it) }
        }
    }

    /**
     * Единая точка входа для действий UI.
     */
    fun onIntent(intent: PatternEditorContract.Intent) {
        when (intent) {
            is PatternEditorContract.Intent.LoadPattern -> loadPattern(intent.patternId)
            is PatternEditorContract.Intent.SelectPattern -> selectPattern(intent.patternId)
            is PatternEditorContract.Intent.SelectRow -> selectRow(intent.rowId)
            is PatternEditorContract.Intent.SelectColumn -> selectColumn(intent.columnStart)
            is PatternEditorContract.Intent.SelectSymbol -> selectSymbol(intent.symbolCode)
            is PatternEditorContract.Intent.ToggleMode -> toggleMode()
            is PatternEditorContract.Intent.AddOperation -> addOperation(intent)
            is PatternEditorContract.Intent.CreatePattern -> createPattern(intent.params)
            PatternEditorContract.Intent.UndoLastOperation, PatternEditorContract.Intent.RedoOperation -> changeHistory(intent)
            is PatternEditorContract.Intent.ShowEditTutorial -> showEditTutorialManually()
            is PatternEditorContract.Intent.DismissEditTutorial -> dismissEditTutorial()
            is PatternEditorContract.Intent.Retry -> retry()
            is PatternEditorContract.Intent.ExportSvg -> exportSvg(intent.outputStream)
            is PatternEditorContract.Intent.ExportPdf -> exportPdf(intent.outputStream)
            is PatternEditorContract.Intent.OpenLegendEditor -> _state.update { it.copy(ui = it.ui.copy(isLegendEditorOpen = true)) }
            is PatternEditorContract.Intent.CloseLegendEditor -> _state.update { it.copy(ui = it.ui.copy(isLegendEditorOpen = false)) }
            is PatternEditorContract.Intent.AddSymbol -> addSymbol(intent)
            is PatternEditorContract.Intent.DeleteSymbol -> deleteSymbol(intent.code)
            is PatternEditorContract.Intent.EditOperation -> _state.update { it.copy(ui = it.ui.copy(editingOperation = intent.operation)) }
            is PatternEditorContract.Intent.EditRow -> _state.update { it.copy(ui = it.ui.copy(editingRow = intent.row)) }
            is PatternEditorContract.Intent.DismissEditor -> _state.update { it.copy(ui = it.ui.copy(editingOperation = null, editingRow = null)) }
            is PatternEditorContract.Intent.UpdateOperation -> updateOperation(intent)
            is PatternEditorContract.Intent.DeleteOperationFromDialog -> deleteOperationFromDialog(intent.operation)
            is PatternEditorContract.Intent.UpdateRowNumber -> updateRowNumber(intent)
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
                        if (_state.value.data.currentPatternId == null && result.data.isNotEmpty()) {
                            val savedId = platformDeps.savedStateHandle.get<Long>(KEY_PATTERN_ID)
                            if (savedId == null) {
                                loadPattern(result.data.first().id)
                            }
                        }
                    }
                    is Result.Error -> {
                        Timber.e(result.error.cause, "Failed to load pattern summaries")
                        _state.update { it.copy(data = it.data.copy(errorRes = R.string.pattern_editor_load_error)) }
                    }
                }
            }
        }
    }

    /**
     * Подписка на настройку видимости кнопки «Добавить» в LegendEditorSheet (7f-D-7).
     *
     * Источник — [SettingsRepository.legendAddButtonVisibleFlow] (DataStore).
     * При смене в SettingsScreen State обновится автоматически.
     * Кнопка всегда видна по умолчанию (default = true в SettingsKeys).
     */
    private fun observeLegendAddButtonSetting() {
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

    /**
     * Смена активной схемы: сброс undo-стека и загрузка новой схемы.
     * Вынесено из [onIntent] ради detekt LongMethod (30/30 = предел).
     */
    private fun selectPattern(patternId: PatternId) {
        _state.update { it.copy(data = it.data.copy(history = EditHistory())) }
        loadPattern(patternId)
    }

    private fun exportSvg(outputStream: OutputStream) = export(outputStream) {
        patternUseCases.exportSvg(ExportPatternSvgParams(it, outputStream))
    }

    private fun exportPdf(outputStream: OutputStream) = export(outputStream) {
        patternUseCases.exportPdf(ExportPatternPdfParams(it, outputStream))
    }

    private fun export(outputStream: OutputStream, write: suspend (Pattern) -> Result<Unit>) {
        val pattern = _state.value.data.pattern
        viewModelScope.launch {
            val saved = outputStream.consume {
                pattern?.let { write(it) } ?: Result.Error(AppError.ValidationError(ErrorCode.SCHEMA_EMPTY))
            }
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
        _state.update { it.copy(data = it.data.copy(isLoading = true, errorRes = null)) }
        loadJob = viewModelScope.launch {
            when (val result = patternUseCases.getPatternById(id)) {
                is Result.Success -> {
                    platformDeps.savedStateHandle[KEY_PATTERN_ID] = id.value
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
                    _state.update {
                        it.copy(data = it.data.copy(isLoading = false, errorRes = R.string.pattern_editor_load_error))
                    }
                }
            }
        }
    }

    private fun selectRow(rowId: PatternRowId) {
        platformDeps.savedStateHandle[KEY_SELECTED_ROW_ID] = rowId.value
        _state.update { it.copy(selection = it.selection.copy(selectedRowId = rowId)) }
    }

    private fun selectColumn(columnStart: ColumnStart) {
        platformDeps.savedStateHandle[KEY_SELECTED_COLUMN] = columnStart.value
        _state.update { it.copy(selection = it.selection.copy(selectedColumn = columnStart)) }
    }

    private fun selectSymbol(symbolCode: String) {
        platformDeps.savedStateHandle[KEY_SELECTED_SYMBOL] = symbolCode
        _state.update { it.copy(selection = it.selection.copy(selectedSymbolCode = symbolCode)) }
    }

    private fun toggleMode() {
        val next = !_state.value.selection.isStickyMode
        platformDeps.savedStateHandle[KEY_IS_STICKY_MODE] = next
        _state.update { it.copy(selection = it.selection.copy(isStickyMode = next)) }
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

    /** Повторная попытка после ошибки загрузки. */
    private fun retry() {
        _state.update { it.copy(data = it.data.copy(errorRes = null)) }
        observePatternSummaries()
        val current = _state.value.data.currentPatternId
            ?: platformDeps.savedStateHandle.get<Long>(KEY_PATTERN_ID)?.let { PatternId.createOrNull(it) }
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
            updateHistory(step.update)
            step.effect?.let { _effect.send(it) }
            loadPattern(step.patternId)
        }
    }

    private fun updateHistory(change: (EditHistory) -> EditHistory) {
        _state.update { it.copy(data = it.data.copy(history = change(it.data.history))) }
    }

    private fun updateOperation(intent: PatternEditorContract.Intent.UpdateOperation) {
        val context = resolveUpdateContext(_state.value, intent)
            ?: return showError(R.string.pattern_editor_operation_not_found)
        executeWithSaving("Failed to update operation", { operationUseCases.updatePatternOperation(context.params) }) { updated ->
            _state.update { it.copy(ui = it.ui.copy(editingOperation = null)) }
            updateHistory { it.replace(updated) }
            loadPattern(context.patternId)
        }
    }

    private fun deleteOperationFromDialog(operation: PatternOperation) {
        val patternId = _state.value.data.currentPatternId ?: return
        val params = DeleteOperationParams(operation.patternRowId, operation.columnStart)
        executeWithSaving("Failed to delete operation", { operationUseCases.deleteOperation(params) }) {
            _state.update { it.copy(ui = it.ui.copy(editingOperation = null)) }
            updateHistory { it.forget(operation) }
            loadPattern(patternId)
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
            updateHistory { it.forgetRow(rowId) }
            loadPattern(patternId)
        }
    }

    private fun addSymbol(intent: PatternEditorContract.Intent.AddSymbol) {
        val patternId = _state.value.data.currentPatternId ?: return
        val params = AddSymbolParams(
            patternId = patternId,
            code = intent.code,
            displayName = intent.displayName,
            textGlyph = intent.textGlyph,
            defaultColumnSpan = intent.defaultColumnSpan
        )
        executeWithSaving("Failed to add symbol", { symbolUseCases.addSymbol(params) }) { loadPattern(patternId) }
    }

    private fun deleteSymbol(code: String) {
        val patternId = _state.value.data.currentPatternId ?: return
        val params = DeleteSymbolParams(patternId = patternId, code = code)
        executeWithSaving("Failed to delete symbol", { symbolUseCases.deleteSymbol(params) }) { loadPattern(patternId) }
    }

    private fun showError(@StringRes res: Int) {
        viewModelScope.launch { _effect.send(PatternEditorContract.Effect.ShowError(res)) }
    }

    private fun showError(error: AppError) {
        viewModelScope.launch { _effect.send(PatternEditorContract.Effect.ShowError(platformDeps.errorStringProvider.getStringRes(error.code))) }
    }

    private companion object {
        const val KEY_PATTERN_ID = "patternId"
        const val KEY_SELECTED_ROW_ID = "selectedRowId"
        const val KEY_SELECTED_COLUMN = "selectedColumn"
        const val KEY_SELECTED_SYMBOL = "selectedSymbolCode"
        const val KEY_IS_STICKY_MODE = "isStickyMode"
    }

    /**
     * Открывает туториал вручную (иконка `?` в TopAppBar).
     *
     * Устанавливает tutorialManuallyRequested = true, чтобы collect из
     * editTutorialShownFlow не закрыл диалог следующим эмитом (например,
     * если в DataStore уже true от предыдущего закрытия).
     */
    private fun showEditTutorialManually() {
        _state.update { it.copy(ui = it.ui.copy(showEditTutorial = true, tutorialManuallyRequested = true)) }
    }

    /**
     * Закрывает туториал и сохраняет флаг в DataStore. При сбое записи
     * туториал всё равно скрыт до конца сеанса.
     */
    private fun dismissEditTutorial() {
        _state.update { it.copy(ui = it.ui.copy(showEditTutorial = false, tutorialManuallyRequested = false)) }
        viewModelScope.launch {
            platformDeps.settingsRepository.setEditTutorialShown(true)
        }
    }
}
