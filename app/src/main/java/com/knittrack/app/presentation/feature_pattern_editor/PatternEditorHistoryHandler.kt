package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.model.AddPatternOperationParams
import com.knittrack.app.domain.service.DeleteOperationParams

/**
 * Изменение после действия с историей; применяет его ViewModel.
 *
 * @property patternId Схема, которую нужно перечитать.
 * @property update Новая история из прежней.
 * @property effect Эффект для экрана, если нужен.
 */
internal data class HistoryStep(
    val patternId: PatternId,
    val update: (OperationHistory) -> OperationHistory,
    val effect: PatternEditorContract.Effect? = null
)

/** Отложенное действие с историей. */
internal typealias HistoryAction = suspend () -> Result<HistoryStep>

/**
 * Добавление, отмена и повтор операций. Состояние не меняет: возвращает
 * [HistoryStep]. `null` вместо действия — выполнять нечего.
 */
internal class PatternEditorHistoryHandler(private val useCases: PatternEditorOperationUseCases) {

    /** Добавляет новую операцию. */
    fun add(context: AddContext): HistoryAction = {
        useCases.addPatternOperation(context.params).map { added ->
            HistoryStep(context.patternId, { it.record(added) }, PatternEditorContract.Effect.OperationAdded(added))
        }
    }

    /** Отменяет последнюю операцию. */
    fun undo(data: PatternEditorContract.DataState): HistoryAction? =
        data.currentPatternId?.let { patternId ->
            data.history.done.lastOrNull()?.let { last -> deleteAction(patternId, last) }
        }

    /** Повторяет последнюю отменённую операцию, если её ряд ещё есть. */
    fun redo(data: PatternEditorContract.DataState): HistoryAction? =
        data.currentPatternId?.let { patternId ->
            data.history.undone.lastOrNull()?.let { operation ->
                data.pattern?.content?.findRowById(operation.patternRowId)
                    ?.let { row -> restoreAction(patternId, operation.toAddParams(patternId, row)) }
            }
        }

    private fun deleteAction(patternId: PatternId, operation: PatternOperation): HistoryAction = {
        useCases.deleteOperation(DeleteOperationParams(operation.patternRowId, operation.columnStart))
            .map { HistoryStep(patternId, OperationHistory::undoLast) }
    }

    private fun restoreAction(patternId: PatternId, params: AddPatternOperationParams): HistoryAction = {
        useCases.addPatternOperation(params)
            .map { restored -> HistoryStep(patternId, { it.redoLast(restored) }) }
    }

    private fun PatternOperation.toAddParams(patternId: PatternId, row: PatternRow) =
        AddPatternOperationParams(
            patternId, row, columnStart, symbol, backSymbol, colorHex,
            columnSpanOverride, rowSpanOverride, repeatCode
        )
}
