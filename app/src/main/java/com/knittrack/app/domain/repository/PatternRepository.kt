package com.knittrack.app.domain.repository

import kotlinx.coroutines.flow.Flow
import com.knittrack.app.domain.model.PatternSummary
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.model.OperationSpan

/** Хранилище агрегата схемы. */
interface PatternRepository {
    /**
     * Загружает схему по id вместе с рядами, легендой и раппортами.
     */
    suspend fun getPatternById(id: PatternId): Result<Pattern>

    /**
     * Возвращает интервалы (columnStart + effectiveSpan), занятые операциями
     * в ряду [rowId]. Используется [AddPatternOperationService] для
     * overlap-check в памяти (O(n), n ≤ 100).
     *
     * @param rowId Идентификатор ряда.
     * @return [Result.Success] со списком интервалов или [Result.Error].
     */
    suspend fun getOperationSpansForRow(rowId: PatternRowId): Result<List<OperationSpan>>

    /**
     * Вставляет операцию в ряд.
     *
     * @param operation Domain-модель операции.
     * @return [Result.Success] или [Result.Error] с [com.knittrack.app.core.common.AppError.DatabaseError].
     */
    /**
     * Поток лёгких проекций всех схем для селектора.
     *
     * ISP: только `id + name`. Полный `Pattern` — через [getPatternById].
     */
    fun getAllPatternSummaries(): Flow<List<PatternSummary>>

    /** Число рядов схемы. */
    suspend fun getRowCount(patternId: PatternId): Result<Int>
    /** Номер ряда по его id. */
    suspend fun getRowNumber(rowId: PatternRowId): Result<Int>
    /** Принадлежит ли ряд схеме. */
    suspend fun existsRow(patternId: PatternId, rowId: PatternRowId): Result<Boolean>

    /** Переносит ряд на новый номер со сдвигом соседних. */
    suspend fun updateRowNumber(patternId: PatternId, rowId: PatternRowId, newRowNumber: RowNumber): Result<Unit>

    /**
     * Удаляет ряд с операциями и закрывает пропуск в нумерации. Прогресс
     * проектов, стоявших на этом ряду, сбрасывается.
     */
    suspend fun deleteRow(rowId: PatternRowId): Result<Unit>

    /** Обновляет операцию; если её нет — [com.knittrack.app.core.common.AppError.NotFoundError]. */
    suspend fun updateOperation(operation: PatternOperation): Result<Unit>

    /** Символы, доступные схеме. */
    suspend fun getSymbolsForPattern(patternId: PatternId): Result<List<Symbol>>
    /** Добавляет символ в легенду. */
    suspend fun addSymbol(symbol: Symbol): Result<Unit>
    /** Удаляет символ схемы. */
    suspend fun deleteSymbol(patternId: PatternId, code: String): Result<Unit>

    /** Добавляет операцию в ряд. */
    suspend fun addOperation(operation: PatternOperation): Result<Unit>

    /**
     * Удаляет операцию по композитному ключу ряда и колонки.
     * 0 строк — [com.knittrack.app.core.common.AppError.NotFoundError].
     */
    suspend fun deleteOperation(rowId: PatternRowId, columnStart: ColumnStart): Result<Unit>

    /**
     * Создаёт схему и [rowCount] пустых рядов.
     * Ряды собирает реализация: у новых рядов ещё нет id.
     */
    suspend fun addPattern(pattern: Pattern, rowCount: RowCount): Result<PatternId>

    /**
     * Удаляет схему с рядами и своими символами. Проекты остаются без схемы,
     * их счётчики рядов не меняются.
     */
    suspend fun deletePattern(id: PatternId): Result<Unit>
}
