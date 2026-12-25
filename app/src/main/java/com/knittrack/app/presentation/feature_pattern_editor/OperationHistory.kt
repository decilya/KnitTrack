package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.domain.entity.PatternOperation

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

    /** Забывает отменённое, например после удаления ряда. */
    fun discardRedo(): OperationHistory = copy(undone = emptyList())
}
