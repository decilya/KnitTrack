package com.knittrack.app.presentation.feature_pattern_editor

import androidx.annotation.StringRes
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.model.PatternSummary
import com.knittrack.app.domain.service.CreatePatternParams
import java.io.OutputStream

/**
 * MVI-контракт экрана Pattern Editor.
 *
 * Отдельный файл (конвенция `TimerContract.kt`, `SettingsContract.kt`):
 * SRP — контракт описывает MVI, VM оркестрирует; OCP — расширение Intent
 * не требует правки VM-файла.
 */
object PatternEditorContract {

    /**
     * Единый снапшот состояния экрана.
     *
     * @property availablePatterns Все схемы для селектора (id + name).
     * @property currentPatternId Выбранная схема.
     * @property pattern Полная загруженная схема (legend, rows, repeats).
     * @property selectedRowId Выбранный ряд на Canvas.
     * @property selectedColumn Выбранная колонка на Canvas.
     * @property selectedSymbolCode Выбранный символ в палитре (sticky mode).
     * @property isStickyMode `true` — sticky (символ «прилип», тап по ячейке =
     *   добавить); `false` — sheet (тап по ячейке → палитра).
     * @property isLoading Загрузка схемы / списка.
     * @property isSaving Guard от double-tap при добавлении операции.
     * @property errorRes Ошибка для snackbar. null — ошибки нет.
     */
    data class State(
        val data: DataState = DataState(),
        val ui: UiState = UiState(),
        val selection: SelectionState = SelectionState()
    )

    /**
     * Данные схемы и стейт загрузки/сохранения.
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
        val editingRow: com.knittrack.app.domain.entity.PatternRow? = null,
        val isLegendEditorOpen: Boolean = false,
        val showLegendAddButton: Boolean = true,
        val showEditTutorial: Boolean = false,
        val tutorialManuallyRequested: Boolean = false
    )

    /**
     * Выделение на Canvas и режим добавления.
     */
    data class SelectionState(
        val selectedRowId: PatternRowId? = null,
        val selectedColumn: ColumnStart? = null,
        val selectedSymbolCode: String? = null,
        val isStickyMode: Boolean = true
    )

    /**
     * Действия пользователя.
     */
    sealed class Intent {
        /** Открыть или закрыть окно редактора; схема не меняется. */
        sealed class Dialog : Intent()
        /** Загрузить схему по id (первый вход / restore). */
        data class LoadPattern(val patternId: PatternId) : Intent()
        /** Переключить схему через селектор. */
        data class SelectPattern(val patternId: PatternId) : Intent()
        /** Выбран ряд. */
        data class SelectRow(val rowId: PatternRowId) : Intent()
        /** Выбрана колонка. */
        data class SelectColumn(val columnStart: ColumnStart) : Intent()
        /** Выбран символ легенды. */
        data class SelectSymbol(val symbolCode: String) : Intent()
        /** Переключить sticky/sheet. */
        object ToggleMode : Intent()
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
        object UndoLastOperation : Intent()

        /** Повторить отменённую операцию. */
        object RedoOperation : Intent()
        /** Открыть диалог редактирования операции. */
        data class EditOperation(val operation: PatternOperation) : Dialog()
        /** Открыть диалог редактирования ряда. */
        data class EditRow(val row: com.knittrack.app.domain.entity.PatternRow) : Dialog()
        /** Закрыть диалог редактирования. */
        object DismissEditor : Dialog()
        /** Обновить операцию. */
        data class UpdateOperation(
            val oldOperation: PatternOperation,
            val newSymbolCode: String,
            val newColumnSpan: Span?,
            val newColorHex: String?,
            /** Оверрайд высоты операции в рядах (rowSpan). null — без оверрайда.
             * @see com.knittrack.app.domain.entity.Span */
            val newRowSpan: Span? = null
        ) : Intent()
        /** Удалить операцию (из диалога). */
        data class DeleteOperationFromDialog(val operation: PatternOperation) : Intent()
        /** Обновить номер ряда. */
        data class UpdateRowNumber(
            val rowId: PatternRowId,
            val newRowNumber: com.knittrack.app.domain.entity.RowNumber
        ) : Intent()
        /** Удалить ряд. */
        data class DeleteRow(val rowId: PatternRowId) : Intent()
        /**
         * Открыть [LegendEditorSheet].
         * Sheet показывает системные (read-only) и кастомные (с кнопкой удаления) символы.
         */
        object OpenLegendEditor : Dialog()

        /**
         * Закрыть [LegendEditorSheet].
         * Свайп вниз или крестик.
         */
        object CloseLegendEditor : Dialog()

        /**
         * Добавить кастомный символ в легенду схемы.
         * Делегирует в AddSymbolUseCase → AddSymbolService → SymbolDao.insertSymbol.
         * Символ создаётся с category = CUSTOM, ownerPatternId = patternId.
         */
        data class AddSymbol(
            val code: String,
            val displayName: String,
            val textGlyph: String,
            val defaultColumnSpan: com.knittrack.app.domain.entity.Span
        ) : Intent()

        /**
         * Удалить кастомный символ из легенды схемы.
         * Делегирует в DeleteSymbolUseCase → DeleteSymbolService → SymbolDao.deleteSymbol.
         * Системные символы (ownerPatternId = null) удалить нельзя → ValidationError.
         * Если символ используется в операциях (FK RESTRICT) → ValidationError от репозитория.
         */
        data class DeleteSymbol(val code: String) : Intent()

        /** Открыть туториал вручную (иконка `?` в TopAppBar). */
        object ShowEditTutorial : Intent()

        /** Закрыть туториал (persist в DataStore через SettingsRepository). */
        object DismissEditTutorial : Intent()

        /** Повторить загрузку после ошибки. */
        object Retry : Intent()

        /**
         * Экспортировать текущую схему в SVG-файл.
         *
         * Поток открывается Screen'ом через SAF
         * (`ActivityResultContracts.CreateDocument("image/svg+xml")`) и
         * передаётся в UseCase. Владение потоком (закрытие) остаётся за
         * Presentation — UseCase пишет строку, но не закрывает поток.
         */
        data class ExportSvg(val outputStream: OutputStream) : Intent()

        /**
         * Экспорт PDF.
         * Presentation — UseCase пишет байты, но не закрывает поток.
         */
        data class ExportPdf(val outputStream: OutputStream) : Intent()
    }

    /**
     * Одноразовые события.
     */
    sealed class Effect {
        /** Показать сообщение об ошибке. */
        data class ShowError(@StringRes val messageResId: Int) : Effect()
        /** Operation несёт созданную операцию (toast / undo — P3). */
        data class OperationAdded(val operation: PatternOperation) : Effect()
        /** SVG-схема успешно сохранена в файл. */
        object ExportSuccess : Effect()
        /** Ошибка экспорта SVG-схемы. */
        object ExportError : Effect()
    }
}
