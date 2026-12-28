package com.knittrack.app.data.repository

import androidx.room.withTransaction
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.TimeProvider
import com.knittrack.app.data.local.AppDatabase
import com.knittrack.app.data.local.PatternDao
import com.knittrack.app.data.local.PatternRepeatDao
import com.knittrack.app.data.local.SymbolDao
import com.knittrack.app.data.local.entity.PatternOperationEntity
import com.knittrack.app.data.local.entity.PatternRowEntity
import com.knittrack.app.data.mapper.toDomain
import com.knittrack.app.data.mapper.toEntity
import com.knittrack.app.data.mapper.toSummary
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.model.OperationSpan
import com.knittrack.app.domain.model.PatternSummary
import com.knittrack.app.domain.repository.PatternRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Собирает [Pattern] из таблиц схем, рядов, операций, символов и раппортов и сохраняет его части. */
class PatternRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val patternDao: PatternDao,
    private val symbolDao: SymbolDao,
    private val patternRepeatDao: PatternRepeatDao,
    private val timeProvider: TimeProvider
) : PatternRepository {

    override suspend fun getPatternById(id: PatternId): Result<Pattern> = databaseCall("getPatternById ${id.value}") {
        val entity = patternDao.getPatternById(id.value)
        if (entity == null) {
            Result.Error(AppError.NotFoundError(ErrorCode.PATTERN_NOT_FOUND, "id=${id.value}"))
        } else {
            val legend = symbolDao.getSymbolsForPattern(id.value).map { it.toDomain() }.toSet()
            val rows = patternDao.getRowsForPattern(id.value)
            val repeats = patternRepeatDao.getRepeatsForPattern(id.value).map { it.toDomain() }
            val operations = patternDao.getAllOperationsForPattern(id.value)
            Result.Success(entity.toDomain(withOperations(rows, legend, operations), legend, repeats))
        }
    }

    /** Порядок операций в ряду — порядок списка из базы. Символа нет в легенде — данные повреждены. */
    private fun withOperations(
        rows: List<PatternRowEntity>,
        legend: Set<Symbol>,
        operations: List<PatternOperationEntity>
    ): List<PatternRow> {
        val symbols = legend.associateBy { it.code }
        val byRow = operations.groupBy({ it.patternRowId }) { operation ->
            val symbol = checkNotNull(symbols[operation.symbolCode]) {
                "Символа ${operation.symbolCode} нет в легенде, ряд ${operation.patternRowId}"
            }
            operation.toDomain(symbol, operation.backSymbolCode?.let(symbols::get))
        }
        return rows.map { it.toDomain(byRow[it.id].orEmpty()) }
    }

    override suspend fun getOperationSpansForRow(rowId: PatternRowId): Result<List<OperationSpan>> =
        databaseCall("getOperationSpansForRow ${rowId.value}") {
            Result.Success(
                patternDao.getOperationSpansForRow(rowId.value).map {
                    OperationSpan(ColumnStart.createOrDefault(it.columnStart), Span.createOrDefault(it.effectiveSpan))
                }
            )
        }

    override suspend fun getSymbolsForPattern(patternId: PatternId): Result<List<Symbol>> =
        databaseCall("getSymbolsForPattern ${patternId.value}") {
            Result.Success(symbolDao.getSymbolsForPattern(patternId.value).map { it.toDomain() })
        }

    override suspend fun addSymbol(symbol: Symbol): Result<Unit> = databaseCall("addSymbol ${symbol.code}") {
        Result.Success(symbolDao.insertSymbolOrThrow(symbol.toEntity()))
    }

    override suspend fun deleteSymbol(patternId: PatternId, code: String): Result<Unit> {
        val isInUse = AppError.ValidationError(ErrorCode.SYMBOL_IN_USE, "code=$code")
        return databaseCall("deleteSymbol $code", conflict = isInUse) {
            if (symbolDao.deleteSymbol(code, patternId.value) == 0) {
                Result.Error(AppError.NotFoundError(ErrorCode.SYMBOL_NOT_FOUND, "code=$code"))
            } else {
                Result.Success(Unit)
            }
        }
    }

    override fun getAllPatternSummaries(): Flow<List<PatternSummary>> =
        patternDao.getAllPatternsFlow().map { patterns -> patterns.map { it.toSummary() } }

    override suspend fun getRowCount(patternId: PatternId): Result<Int> =
        databaseCall("getRowCount ${patternId.value}") { Result.Success(patternDao.getRowCount(patternId.value)) }

    override suspend fun addRow(patternId: PatternId): Result<Unit> = databaseCall("addRow ${patternId.value}") {
        database.withTransaction {
            val number = patternDao.getNextRowNumber(patternId.value)
            patternDao.insertRowOrThrow(PatternRowEntity(patternId = patternId.value, rowNumber = number))
        }
        Result.Success(Unit)
    }

    override suspend fun existsRow(patternId: PatternId, rowId: PatternRowId): Result<Boolean> =
        databaseCall("existsRow ${rowId.value}") {
            Result.Success(patternDao.existsRow(rowId.value, patternId.value))
        }

    override suspend fun updateRowNumber(
        patternId: PatternId,
        rowId: PatternRowId,
        newRowNumber: RowNumber
    ): Result<Unit> = changeRow("updateRowNumber", rowId) { row ->
        if (row.rowNumber != newRowNumber.value) patternDao.moveRow(row, newRowNumber.value)
    }

    override suspend fun deleteRow(rowId: PatternRowId): Result<Unit> = changeRow("deleteRow", rowId) { row ->
        // Сначала прогресс проектов на этом ряду: иначе триггер не даст удалить ряд.
        database.projectDao().clearProgressForRow(row.id, timeProvider.currentTimeMillis())
        patternDao.deleteRowAndCloseGap(row)
    }

    private suspend fun changeRow(
        operation: String,
        rowId: PatternRowId,
        change: suspend (PatternRowEntity) -> Unit
    ): Result<Unit> = databaseCall("$operation ${rowId.value}") {
        database.withTransaction {
            when (val row = patternDao.findRow(rowId.value)) {
                null -> Result.Error(AppError.NotFoundError(ErrorCode.ROW_NOT_FOUND, "id=${rowId.value}"))
                else -> Result.Success(change(row))
            }
        }
    }

    override suspend fun updateOperation(operation: PatternOperation): Result<Unit> =
        changeExisting("updateOperation", noOperation(operation.patternRowId, operation.columnStart)) {
            patternDao.updateOperation(operation.toEntity())
        }

    override suspend fun addOperation(operation: PatternOperation): Result<Unit> =
        databaseCall("addOperation rowId=${operation.patternRowId.value} col=${operation.columnStart.value}") {
            Result.Success(patternDao.insertOperationOrThrow(operation.toEntity()))
        }

    override suspend fun deleteOperation(rowId: PatternRowId, columnStart: ColumnStart): Result<Unit> =
        changeExisting("deleteOperation", noOperation(rowId, columnStart)) {
            patternDao.deleteOperation(rowId.value, columnStart.value)
        }

    private fun noOperation(rowId: PatternRowId, column: ColumnStart) =
        AppError.NotFoundError(ErrorCode.OPERATION_NOT_FOUND, "rowId=${rowId.value}, col=${column.value}")

    override suspend fun addPattern(pattern: Pattern, rowCount: RowCount): Result<PatternId> =
        databaseCall("addPattern") {
            database.withTransaction {
                val patternId = patternDao.insertPatternOrThrow(pattern.toEntity())
                patternDao.insertRowsOrThrow(
                    (1..rowCount.value).map { number -> PatternRowEntity(patternId = patternId, rowNumber = number) }
                )
                Result.Success(PatternId.create(patternId))
            }
        }

    override suspend fun deletePattern(id: PatternId): Result<Unit> {
        val noPattern = AppError.NotFoundError(ErrorCode.PATTERN_NOT_FOUND, "id=${id.value}")
        return changeExisting("deletePattern ${id.value}", noPattern) {
            database.withTransaction {
                // Сначала проекты: иначе триггер не даст удалить ряд, на котором посчитаны петли.
                database.projectDao().detachPattern(id.value, timeProvider.currentTimeMillis())
                patternDao.deletePatternWithContent(id.value)
            }
        }
    }
}
