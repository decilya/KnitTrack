package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRowId

/** Максимум операций, которые можно отменить. */
private const val UNDO_LIMIT = 25

/**
 * История добавленных в этом сеансе операций. Живёт только в памяти.
 *
 * @property done Добавленные операции, последняя — в конце.
 * @property undone Отменённые операции, доступные для повтора.
 */
data class OperationHistory(
    val done: List<PatternOperation> = emptyList(),
    val undone: List<PatternOperation> = emptyList()
) {
    /** Новая операция: повторять отменённое после неё уже нельзя. */
    fun record(operation: PatternOperation): OperationHistory =
        OperationHistory((done + operation).takeLast(UNDO_LIMIT))

    /** Последняя операция отменена. */
    fun undoLast(): OperationHistory = OperationHistory(done.dropLast(1), undone + done.takeLast(1))

    /** Отменённая операция добавлена заново как [restored]. */
    fun redoLast(restored: PatternOperation): OperationHistory =
        OperationHistory((done + restored).takeLast(UNDO_LIMIT), undone.dropLast(1))

    /** Операция изменена вручную: отменять нужно её новый вид. */
    fun replace(updated: PatternOperation): OperationHistory =
        OperationHistory(done.map { if (it.isInSameCell(updated)) updated else it })

    /** Операция удалена вручную: отменять её больше нельзя. */
    fun forget(deleted: PatternOperation): OperationHistory =
        OperationHistory(done.filterNot { it.isInSameCell(deleted) })

    /** Ряд удалён вместе со своими операциями. */
    fun forgetRow(rowId: PatternRowId): OperationHistory =
        OperationHistory(done.filterNot { it.patternRowId == rowId })

    private fun PatternOperation.isInSameCell(other: PatternOperation): Boolean =
        patternRowId == other.patternRowId && columnStart == other.columnStart
}
