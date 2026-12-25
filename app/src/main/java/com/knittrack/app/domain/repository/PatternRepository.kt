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
     * Загружает операции ряда с полной доменной моделью [com.knittrack.app.domain.entity.PatternOperation].
     *
     * Символы операций (`pattern_operations.symbol_code` → `symbols.code`) резолвятся
     * через legend схемы — поэтому нужен `patternId`, а не только `rowId`.
     *
     * @param patternId Схема-владелец (для загрузки legend).
     * @param rowId Ряд-владелец.
     * @return [Result.Success] со списком операций, упорядоченных по `columnStart`;
     *   [Result.Error] с [com.knittrack.app.core.common.AppError.DatabaseError] при сбое БД.
     */
    suspend fun getOperationsForRow(
        patternId: PatternId,
        rowId: PatternRowId
    ): Result<List<PatternOperation>>

    /**
     * Поток лёгких проекций всех схем для селектора (7f-B).
     *
     * ISP: только `id + name`. Полный `Pattern` — через [getPatternById].
     */
    fun getAllPatternSummaries(): Flow<List<PatternSummary>>

    /**
     * Обновляет существующую операцию в БД.
     * 
     * @param operation Domain-модель обновленной операции.
     * @return [Result.Success], если операция была найдена и обновлена. 
     *         [Result.Error] с [com.knittrack.app.core.common.AppError.NotFoundError], если операции нет.
     */
    /**
     * Удаляет ряд по его ID.
     * Операции внутри ряда удаляются каскадно на уровне БД.
     * Если ряд используется как текущий в проектах, их прогресс сбрасывается.
     */
    /**
     * Перемещает ряд на новый номер, сдвигая соседние (транзакция).
     */
    suspend fun getRowCount(patternId: PatternId): Result<Int>
    /** Номер ряда по его id. */
    suspend fun getRowNumber(rowId: PatternRowId): Result<Int>
    /** Принадлежит ли ряд схеме. */
    suspend fun existsRow(patternId: PatternId, rowId: PatternRowId): Result<Boolean>

    /** Переносит ряд на новый номер со сдвигом соседних. */
    suspend fun updateRowNumber(patternId: PatternId, rowId: PatternRowId, newRowNumber: RowNumber): Result<Unit>

    /** Удаляет ряд. */
    suspend fun deleteRow(rowId: PatternRowId): Result<Unit>

    /** Обновляет операцию. */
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
}
