package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber

/** Максимум правок, которые можно отменить. */
private const val UNDO_LIMIT = 25

/** Правка схемы, которую можно отменить и повторить. */
sealed interface EditorChange {

    /** Добавлена операция. */
    data class OperationAdded(val operation: PatternOperation) : EditorChange

    /** Ряд перенесён с места [from] на место [to]. */
    data class RowMoved(val rowId: PatternRowId, val from: RowNumber, val to: RowNumber) : EditorChange
}

/**
 * История правок схемы за этот сеанс. Живёт только в памяти.
 *
 * @property done Сделанные правки, последняя — в конце.
 * @property undone Отменённые правки, доступные для повтора.
 */
data class EditHistory(
    val done: List<EditorChange> = emptyList(),
    val undone: List<EditorChange> = emptyList()
) {
    /** Новая правка: повторять отменённое после неё уже нельзя. */
    fun record(change: EditorChange): EditHistory = EditHistory((done + change).takeLast(UNDO_LIMIT))

    /** Последняя правка отменена. */
    fun undoLast(): EditHistory = EditHistory(done.dropLast(1), undone + done.takeLast(1))

    /** Отменённая правка сделана заново как [restored]. */
    fun redoLast(restored: EditorChange): EditHistory =
        EditHistory((done + restored).takeLast(UNDO_LIMIT), undone.dropLast(1))

    /** Операция изменена вручную: отменять нужно её новый вид. */
    fun replace(updated: PatternOperation): EditHistory = EditHistory(
        done.map { if (it.isInCellOf(updated)) EditorChange.OperationAdded(updated) else it }
    )

    /** Операция удалена вручную: отменять её больше нельзя. */
    fun forget(deleted: PatternOperation): EditHistory = EditHistory(done.filterNot { it.isInCellOf(deleted) })

    /** Ряд удалён вместе с операциями; номера рядов сменились, поэтому переносы тоже забываются. */
    fun forgetRow(rowId: PatternRowId): EditHistory = EditHistory(
        done.filter { it is EditorChange.OperationAdded && it.operation.patternRowId != rowId }
    )

    private fun EditorChange.isInCellOf(other: PatternOperation): Boolean =
        this is EditorChange.OperationAdded &&
            operation.patternRowId == other.patternRowId && operation.columnStart == other.columnStart
}
