package com.knittrack.app.presentation.feature_pattern_editor

import androidx.annotation.StringRes
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.model.PatternSummary
import com.knittrack.app.domain.service.CreatePatternParams
import java.io.OutputStream

/** MVI-контракт редактора схемы. */
object PatternEditorContract {

    /** Состояние экрана: схема, открытые окна и выделение. */
    data class State(
        val data: DataState = DataState(),
        val ui: UiState = UiState(),
        val selection: SelectionState = SelectionState()
    )

    /**
     * Схема и её загрузка.
     *
     * @property availablePatterns Все схемы для выбора.
     * @property pattern Открытая схема целиком.
     * @property isSaving Идёт сохранение: повторное нажатие не должно добавить ещё одну операцию.
     * @property errorRes Почему схемы нет; null — ошибки нет.
     */
    data class DataState(
        val availablePatterns: List<PatternSummary> = emptyList(),
        val currentPatternId: PatternId? = null,
        val pattern: Pattern? = null,
        val isLoading: Boolean = false,
        val isSaving: Boolean = false,
        @StringRes val errorRes: Int? = null,
        val history: EditHistory = EditHistory()
    )

    /**
     * UI-состояние (диалоги, туториал).
     */
    data class UiState(
        val editingOperation: PatternOperation? = null,
        val editingRow: PatternRow? = null,
        val isLegendEditorOpen: Boolean = false,
        val showLegendAddButton: Boolean = true,
        val showEditTutorial: Boolean = false,
        val tutorialManuallyRequested: Boolean = false
    ) {
        /** Окна после действия [intent]. */
        fun after(intent: Intent.Dialog): UiState = when (intent) {
            is Intent.OpenLegendEditor -> copy(isLegendEditorOpen = true)
            is Intent.CloseLegendEditor -> copy(isLegendEditorOpen = false)
            is Intent.EditOperation -> copy(editingOperation = intent.operation)
            is Intent.EditRow -> copy(editingRow = intent.row)
            is Intent.DismissEditor -> copy(editingOperation = null, editingRow = null)
        }
    }

    /**
     * Выделение на схеме и способ добавления.
     *
     * @property isStickyMode true — нажатие ставит выбранный символ; false — открывает выбор символа.
     */
    data class SelectionState(
        val selectedRowId: PatternRowId? = null,
        val selectedColumn: ColumnStart? = null,
        val selectedSymbolCode: String? = null,
        val isStickyMode: Boolean = true
    ) {
        /** Выделение после действия [intent]. */
        fun after(intent: Intent.Selecting): SelectionState = when (intent) {
            is Intent.SelectRow -> copy(selectedRowId = intent.rowId)
            is Intent.SelectColumn -> copy(selectedColumn = intent.columnStart)
            is Intent.SelectSymbol -> copy(selectedSymbolCode = intent.symbolCode)
            is Intent.ToggleMode -> copy(isStickyMode = !isStickyMode)
        }
    }

    /**
     * Действия пользователя.
     */
    sealed class Intent {
        /** Что выделено на схеме и как ставятся символы. */
        sealed class Selecting : Intent()

        /** Открыть или закрыть окно редактора; схема не меняется. */
        sealed class Dialog : Intent()
        /** Открыть схему. */
        data class SelectPattern(val patternId: PatternId) : Intent()
        /** Выбран ряд. */
        data class SelectRow(val rowId: PatternRowId) : Selecting()
        /** Выбрана колонка. */
        data class SelectColumn(val columnStart: ColumnStart) : Selecting()
        /** Выбран символ легенды. */
        data class SelectSymbol(val symbolCode: String) : Selecting()
        /** Переключить sticky/sheet. */
        data object ToggleMode : Selecting()
        /** Добавить операцию в выбранную ячейку. */
        data class AddOperation(
            val rowId: PatternRowId,
            val columnStart: ColumnStart
        ) : Intent()
        /** Создать новую схему. */
        data class CreatePattern(val params: CreatePatternParams) : Intent()
        /** Удалить схему из списка. */
        data class DeletePattern(val patternId: PatternId) : Intent()
        /** Снять последнюю операцию со стека undo. */
        data object UndoLastOperation : Intent()

        /** Повторить отменённую операцию. */
        data object RedoOperation : Intent()
        /** Открыть диалог редактирования операции. */
        data class EditOperation(val operation: PatternOperation) : Dialog()
        /** Открыть диалог редактирования ряда. */
        data class EditRow(val row: PatternRow) : Dialog()
        /** Закрыть диалог редактирования. */
        data object DismissEditor : Dialog()
        /** Обновить операцию. */
        data class UpdateOperation(
            val oldOperation: PatternOperation,
            val newSymbolCode: String,
            val newColumnSpan: Span?,
            val newColorHex: String?,
            /** Своя высота операции в рядах; null — как у символа. */
            val newRowSpan: Span? = null
        ) : Intent()
        /** Удалить операцию (из диалога). */
        data class DeleteOperationFromDialog(val operation: PatternOperation) : Intent()
        /** Обновить номер ряда. */
        data class UpdateRowNumber(
            val rowId: PatternRowId,
            val newRowNumber: RowNumber
        ) : Intent()
        /** Добавить пустой ряд в конец схемы. */
        data object AddRow : Intent()
        /** Удалить ряд. */
        data class DeleteRow(val rowId: PatternRowId) : Intent()
        /**
         * Открыть [LegendEditorSheet].
         * Sheet показывает системные (read-only) и кастомные (с кнопкой удаления) символы.
         */
        data object OpenLegendEditor : Dialog()

        /**
         * Закрыть [LegendEditorSheet].
         * Свайп вниз или крестик.
         */
        data object CloseLegendEditor : Dialog()

        /** Добавить свой символ в легенду схемы. */
        data class AddSymbol(
            val displayName: String,
            val textGlyph: String,
            val defaultColumnSpan: Span
        ) : Intent()

        /** Удалить свой символ; стоящий на схеме и системный не удаляются. */
        data class DeleteSymbol(val code: String) : Intent()

        /** Открыть туториал вручную (иконка `?` в TopAppBar). */
        data object ShowEditTutorial : Intent()

        /** Закрыть туториал (persist в DataStore через SettingsRepository). */
        data object DismissEditTutorial : Intent()

        /** Повторить загрузку после ошибки. */
        data object Retry : Intent()

        /** Сохранить схему в SVG, в файл, который открывает [open]. */
        data class ExportSvg(val open: () -> OutputStream?) : Intent()

        /** Сохранить схему в PDF, в файл, который открывает [open]. */
        data class ExportPdf(val open: () -> OutputStream?) : Intent()
    }

    /**
     * Одноразовые события.
     */
    sealed class Effect {
        /** Показать сообщение об ошибке. */
        data class ShowError(@StringRes val messageResId: Int) : Effect()
        /** SVG-схема успешно сохранена в файл. */
        data object ExportSuccess : Effect()
        /** Ошибка экспорта SVG-схемы. */
        data object ExportError : Effect()
    }
}
