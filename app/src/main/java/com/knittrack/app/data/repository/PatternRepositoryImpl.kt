package com.knittrack.app.data.repository

import com.knittrack.app.core.common.ErrorCode

import androidx.room.withTransaction
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.Flow
import com.knittrack.app.domain.model.PatternSummary
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.data.local.AppDatabase
import com.knittrack.app.data.local.PatternDao
import com.knittrack.app.data.local.PatternRepeatDao
import com.knittrack.app.data.local.SymbolDao
import com.knittrack.app.data.local.entity.PatternOperationEntity
import com.knittrack.app.data.local.entity.PatternRowEntity
import com.knittrack.app.data.mapper.toDomain
import com.knittrack.app.data.mapper.toEntity
import com.knittrack.app.data.mapper.toSummary
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.model.OperationSpan
import com.knittrack.app.domain.repository.PatternRepository
import kotlinx.coroutines.CancellationException
import timber.log.Timber
import javax.inject.Inject

/**
 * Реализация [PatternRepository], инкапсулирующая сборку агрегата [Pattern]
 * из пяти таблиц: `patterns`, `pattern_rows`, `pattern_operations`,
 * `symbols`, `pattern_repeats`.
 *
 * [getPatternById] делает 5 запросов. Операции — один SQL на схему, не N+1.
 * Для единичного вызова приемлемо (P2 в TECHDEBT: batch при списке).
 *
 * Все catch-блоки сначала отлавливают [CancellationException] и пробрасывают
 * её дальше: отмена корутины — не ошибка, а сигнал.
 */
class PatternRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val patternDao: PatternDao,
    private val symbolDao: SymbolDao,
    private val patternRepeatDao: PatternRepeatDao
) : PatternRepository {

    /**
     * Загружает схему по id вместе с рядами, операциями, легендой и раппортами.
     *
     * @param id Идентификатор схемы.
     * @return [Result.Success] с полным [Pattern],
     *   [Result.Error] с [AppError.NotFoundError] если схемы нет,
     *   или [AppError.DatabaseError] при сбое БД.
     */
    override suspend fun getPatternById(id: PatternId): Result<Pattern> = try {
        val entity = patternDao.getPatternById(id.value)
        if (entity != null) {
            val rows = patternDao.getRowsForPattern(id.value)
            val symbols = symbolDao.getSymbolsForPattern(id.value)
            val repeats = patternRepeatDao.getRepeatsForPattern(id.value)
            val operations = patternDao.getAllOperationsForPattern(id.value)
            val legend = symbols.map { it.toDomain() }.toSet()
            when (val attached = attachOperations(rows, legend, operations)) {
                is Result.Error -> attached
                is Result.Success -> Result.Success(
                    entity.toDomain(
                        rows = emptyList(),
                        legend = legend,
                        repeats = repeats.map { it.toDomain() }
                    ).copy(rows = attached.data)
                )
            }
        } else {
            Result.Error(AppError.NotFoundError(ErrorCode.PATTERN_NOT_FOUND, "id=${id.value}"))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "getPatternById id=%d failed", id.value)
        Result.Error(AppError.DatabaseError(e))
    }

    /**
     * Клеит операции на ряды. Порядок внутри ряда — порядок списка DAO
     * (SQL `ORDER BY column_start`). Нет символа в легенде — [AppError.DatabaseError].
     * Нет изнаночного символа — `backSymbol = null`.
     */
    private fun attachOperations(
        rows: List<PatternRowEntity>,
        legend: Set<Symbol>,
        operations: List<PatternOperationEntity>
    ): Result<List<PatternRow>> {
        val byCode = legend.associateBy { it.code }
        val byRow = mutableMapOf<Long, MutableList<PatternOperation>>()
        for (entity in operations) {
            val symbol = byCode[entity.symbolCode]
                ?: return Result.Error(
                    AppError.DatabaseError(
                        IllegalStateException(
                            "Symbol '${entity.symbolCode}' not found in legend " +
                                "for operation row=${entity.patternRowId}"
                        )
                    )
                )
            val backSymbol = entity.backSymbolCode?.let { byCode[it] }
            byRow.getOrPut(entity.patternRowId) { mutableListOf() }
                .add(entity.toDomain(symbol, backSymbol))
        }
        return Result.Success(
            rows.map { rowEntity ->
                rowEntity.toDomain().copy(
                    operations = byRow[rowEntity.id] ?: emptyList()
                )
            }
        )
    }

    /**
     * Возвращает интервалы операций в ряду для overlap-check.
     *
     * Проекция `OperationSpanProjection` мапится в Domain-модель [OperationSpan]
     * с VO-типами ([ColumnStart], [Span]).
     */
    override suspend fun getOperationSpansForRow(
        rowId: PatternRowId
    ): Result<List<OperationSpan>> = try {
        val projections = patternDao.getOperationSpansForRow(rowId.value)
        Result.Success(
            projections.map {
                OperationSpan(
                    columnStart = ColumnStart.createOrDefault(it.columnStart),
                    span = Span.createOrDefault(it.effectiveSpan)
                )
            }
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "getOperationSpansForRow rowId=%d failed", rowId.value)
        Result.Error(AppError.DatabaseError(e))
    }

    /**
     * Загружает операции ряда и резолвит символы через legend схемы.
     *
     * `pattern_operations.symbol_code` — FK на `symbols.code`. Чтобы смапить
     * `PatternOperationEntity` → `PatternOperation` (с полным `Symbol`),
     * загружаем legend схемы (`symbolDao.getSymbolsForPattern`) и делаем
     * lookup по `code`.
     */
    override suspend fun getSymbolsForPattern(patternId: PatternId): Result<List<Symbol>> = try {
        val entities = symbolDao.getSymbolsForPattern(patternId.value)
        Result.Success(entities.map { it.toDomain() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "getSymbolsForPattern patternId=%d failed", patternId.value)
        Result.Error(AppError.DatabaseError(e))
    }

    override suspend fun addSymbol(symbol: Symbol): Result<Unit> = try {
        symbolDao.insertSymbol(symbol.toEntity())
        Result.Success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "addSymbol code=%s failed", symbol.code)
        Result.Error(AppError.DatabaseError(e))
    }

    override suspend fun deleteSymbol(patternId: PatternId, code: String): Result<Unit> = try {
        val rows = symbolDao.deleteSymbol(code, patternId.value)
        if (rows == 0) {
            Result.Error(AppError.NotFoundError(ErrorCode.SYMBOL_NOT_FOUND, "code=$code"))
        } else {
            Result.Success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // FK ON DELETE RESTRICT выбросит SQLiteConstraintException, если символ используется
        Timber.e(e, "deleteSymbol code=%s failed (likely in use)", code)
        if (e.message?.contains("FOREIGN KEY constraint failed") == true) {
            Result.Error(AppError.ValidationError(ErrorCode.SYMBOL_IN_USE, "code=$code"))
        } else {
            Result.Error(AppError.DatabaseError(e))
        }
    }

    override suspend fun getOperationsForRow(
        patternId: PatternId,
        rowId: PatternRowId
    ): Result<List<PatternOperation>> = try {
        val symbols = symbolDao.getSymbolsForPattern(patternId.value)
            .map { it.toDomain() }
            .associateBy { it.code }
        val entities = patternDao.getOperationsForRow(rowId.value)
        val operations = entities.map { entity ->
            val symbol = symbols[entity.symbolCode]
                ?: return Result.Error(
                    AppError.DatabaseError(
                        IllegalStateException(
                            "Symbol '${entity.symbolCode}' not found in legend for pattern ${patternId.value}"
                        )
                    )
                )
            val backSymbol = entity.backSymbolCode?.let { symbols[it] }
            entity.toDomain(symbol, backSymbol)
        }
        Result.Success(operations)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "getOperationsForRow patternId=%d rowId=%d failed", patternId.value, rowId.value)
        Result.Error(AppError.DatabaseError(e))
    }

    override fun getAllPatternSummaries(): Flow<List<PatternSummary>> =
        patternDao.getAllPatternsFlow().map { entities ->
            entities.map { it.toSummary() }
        }

    /**
     * Вставляет операцию в ряд через пакетный [PatternDao.insertOperations].
     */
    override suspend fun getRowCount(patternId: PatternId): Result<Int> = try {
        Result.Success(patternDao.getRowCount(patternId.value))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "getRowCount patternId=%d failed", patternId.value)
        Result.Error(AppError.DatabaseError(e))
    }

    override suspend fun getRowNumber(rowId: PatternRowId): Result<Int> = try {
        val number = patternDao.getRowNumber(rowId.value)
        if (number != null) Result.Success(number) else Result.Error(AppError.NotFoundError(ErrorCode.ROW_NOT_FOUND))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "getRowNumber rowId=%d failed", rowId.value)
        Result.Error(AppError.DatabaseError(e))
    }

    override suspend fun existsRow(patternId: PatternId, rowId: PatternRowId): Result<Boolean> = try {
        Result.Success(patternDao.existsRow(rowId.value, patternId.value))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "existsRow patternId=%d rowId=%d failed", patternId.value, rowId.value)
        Result.Error(AppError.DatabaseError(e))
    }

    override suspend fun updateRowNumber(
        patternId: PatternId,
        rowId: PatternRowId,
        newRowNumber: RowNumber
    ): Result<Unit> = try {
        database.withTransaction {
            val oldRowNumber = patternDao.getRowNumber(rowId.value)
                ?: return@withTransaction Result.Error(AppError.NotFoundError(ErrorCode.ROW_NOT_FOUND))

            if (oldRowNumber == newRowNumber.value) {
                return@withTransaction Result.Success(Unit)
            }

            patternDao.updateRowNumber(rowId.value, TEMP_ROW_NUMBER)

            if (oldRowNumber < newRowNumber.value) {
                patternDao.shiftRowNumbersDown(patternId.value, oldRowNumber, newRowNumber.value)
            } else {
                patternDao.shiftRowNumbersUp(patternId.value, newRowNumber.value, oldRowNumber)
            }

            patternDao.updateRowNumber(rowId.value, newRowNumber.value)

            Result.Success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "updateRowNumber patternId=%d rowId=%d newNum=%d failed", patternId.value, rowId.value, newRowNumber.value)
        Result.Error(AppError.DatabaseError(e))
    }

    override suspend fun deleteRow(rowId: PatternRowId): Result<Unit> = try {
        val deletedRows = database.withTransaction {
            // 1. Сбрасываем прогресс в проектах, которые стоят на этом ряду,
            // чтобы не сработал триггер и не упало удаление.
            database.projectDao().clearProgressForRow(rowId.value)
            // 2. Удаляем сам ряд (операции удалятся каскадно).
            patternDao.deleteRow(rowId.value)
        }
        
        if (deletedRows == 0) {
            Result.Error(AppError.NotFoundError(ErrorCode.ROW_NOT_FOUND, "id=${rowId.value}"))
        } else {
            Result.Success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "deleteRow rowId=%d failed", rowId.value)
        Result.Error(AppError.DatabaseError(e))
    }

    override suspend fun updateOperation(operation: PatternOperation): Result<Unit> = try {
        val rows = patternDao.updateOperation(
            rowId = operation.patternRowId.value,
            columnStart = operation.columnStart.value,
            symbolCode = operation.symbol.code,
            backSymbolCode = operation.backSymbol?.code,
            colorHex = operation.colorHex,
            columnSpanOverride = operation.columnSpanOverride?.value,
                rowSpanOverride = operation.rowSpanOverride?.value,
            repeatCode = operation.repeatCode
        )
        
        // Если 0 строк, значит операции с таким PK не было
        if (rows == 0) {
            Result.Error(AppError.NotFoundError(ErrorCode.OPERATION_NOT_FOUND, "rowId=${operation.patternRowId.value}, col=${operation.columnStart.value}"))
        } else {
            Result.Success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "updateOperation rowId=%d column=%d failed", operation.patternRowId.value, operation.columnStart.value)
        Result.Error(AppError.DatabaseError(e))
    }

    override suspend fun addOperation(operation: PatternOperation): Result<Unit> = try {
        patternDao.insertOperations(listOf(operation.toEntity()))
        Result.Success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(
            e,
            "addOperation rowId=%d columnStart=%d failed",
            operation.patternRowId.value,
            operation.columnStart.value
        )
        Result.Error(AppError.DatabaseError(e))
    }

    override suspend fun deleteOperation(
        rowId: PatternRowId,
        columnStart: ColumnStart
    ): Result<Unit> = try {
        val rows = patternDao.deleteOperation(rowId.value, columnStart.value)
        if (rows == 0) {
            Result.Error(
                AppError.NotFoundError(
                    ErrorCode.OPERATION_NOT_FOUND,
                    "rowId=${rowId.value}, col=${columnStart.value}"
                )
            )
        } else {
            Result.Success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "deleteOperation rowId=%d column=%d failed", rowId.value, columnStart.value)
        Result.Error(AppError.DatabaseError(e))
    }

    override suspend fun addPattern(pattern: Pattern, rowCount: RowCount): Result<PatternId> = try {
        val id = database.withTransaction {
            val patternId = patternDao.insertPattern(pattern.toEntity())
            if (rowCount.value > 0) {
                patternDao.insertRows(emptyRows(patternId, rowCount.value))
            }
            PatternId.create(patternId)
        }
        Result.Success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "addPattern failed")
        Result.Error(AppError.DatabaseError(e))
    }

    private fun emptyRows(patternId: Long, count: Int): List<PatternRowEntity> =
        (1..count).map { index ->
            PatternRowEntity(id = 0L, patternId = patternId, rowNumber = index)
        }

    private companion object {
        /**
         * Временный номер ряда, чтобы освободить старую позицию при перемещении.
         * Должен быть достаточно большим, чтобы не пересечься с реальными рядами.
         */
        /**
         * Временный row_number для двухшагового перемещения ряда.
         *
         * `Int.MAX_VALUE` гарантированно больше любого валидного
         * row_number (1..rowCount) — shift-запросы `shiftRowNumbersDown/Up`
         * с условием `row_number <= :new` / `row_number < :old` его
         * не затрагивают, что исключает UNIQUE-конфликт в промежуточном
         * состоянии (P2-5, 02.11.2026: заменён с magic `999_999`).
         */
        const val TEMP_ROW_NUMBER = Int.MAX_VALUE
    }
}
