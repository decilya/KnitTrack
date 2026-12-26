package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.model.AddPatternOperationParams
import com.knittrack.app.domain.service.DeleteOperationParams
import com.knittrack.app.domain.service.UpdatePatternRowNumberParams
import com.knittrack.app.presentation.feature_pattern_editor.EditorChange.OperationAdded
import com.knittrack.app.presentation.feature_pattern_editor.EditorChange.RowMoved

/**
 * Изменение после действия с историей; применяет его ViewModel.
 *
 * @property patternId Схема, которую нужно перечитать.
 * @property update Новая история из прежней.
 * @property effect Эффект для экрана, если нужен.
 */
internal data class HistoryStep(
    val patternId: PatternId,
    val update: (EditHistory) -> EditHistory,
    val effect: PatternEditorContract.Effect? = null
)

/** Отложенное действие с историей. */
internal typealias HistoryAction = suspend () -> Result<HistoryStep>

/**
 * Правки схемы, их отмена и повтор. Состояние не меняет: возвращает
 * [HistoryStep]. `null` вместо действия — выполнять нечего.
 */
internal class EditHistoryCommands(
    private val operations: PatternEditorOperationUseCases,
    private val rows: PatternEditorRowUseCases
) {

    /** Добавляет новую операцию. */
    fun add(context: AddContext): HistoryAction = {
        operations.addPatternOperation(context.params).map { added ->
            HistoryStep(
                context.patternId,
                { it.record(OperationAdded(added)) },
                PatternEditorContract.Effect.OperationAdded(added)
            )
        }
    }

    /** Переносит ряд. */
    fun move(patternId: PatternId, move: RowMoved): HistoryAction =
        moveAction(patternId, move, move.to) { it.record(move) }

    /** Отменяет последнюю правку. */
    fun undo(data: PatternEditorContract.DataState): HistoryAction? =
        data.currentPatternId?.let { patternId ->
            when (val last = data.history.done.lastOrNull()) {
                is OperationAdded -> deleteAction(patternId, last.operation)
                is RowMoved -> moveAction(patternId, last, last.from, EditHistory::undoLast)
                null -> null
            }
        }

    /** Повторяет последнюю отменённую правку; операцию — если её ряд ещё есть. */
    fun redo(data: PatternEditorContract.DataState): HistoryAction? =
        data.currentPatternId?.let { patternId ->
            when (val last = data.history.undone.lastOrNull()) {
                is OperationAdded -> data.pattern?.content?.findRowById(last.operation.patternRowId)
                    ?.let { row -> restoreAction(patternId, last.operation.toAddParams(patternId, row)) }
                is RowMoved -> moveAction(patternId, last, last.to) { it.redoLast(last) }
                null -> null
            }
        }

    private fun moveAction(
        patternId: PatternId,
        move: RowMoved,
        target: RowNumber,
        update: (EditHistory) -> EditHistory
    ): HistoryAction = {
        rows.updatePatternRowNumber(UpdatePatternRowNumberParams(patternId, move.rowId, target))
            .map { HistoryStep(patternId, update) }
    }

    private fun deleteAction(patternId: PatternId, operation: PatternOperation): HistoryAction = {
        operations.deleteOperation(DeleteOperationParams(operation.patternRowId, operation.columnStart))
            .map { HistoryStep(patternId, EditHistory::undoLast) }
    }

    private fun restoreAction(patternId: PatternId, params: AddPatternOperationParams): HistoryAction = {
        operations.addPatternOperation(params)
            .map { restored -> HistoryStep(patternId, { it.redoLast(OperationAdded(restored)) }) }
    }

    private fun PatternOperation.toAddParams(patternId: PatternId, row: PatternRow) =
        AddPatternOperationParams(
            patternId, row, columnStart, symbol, backSymbol, colorHex,
            columnSpanOverride, rowSpanOverride, repeatCode
        )
}
