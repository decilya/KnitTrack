package com.knittrack.app.data.local

import androidx.room.Transaction
import androidx.room.*
import com.knittrack.app.data.local.entity.PatternEntity
import com.knittrack.app.data.local.entity.PatternRowEntity
import com.knittrack.app.data.local.entity.PatternOperationEntity
import kotlinx.coroutines.flow.Flow

/** Номер переносимого ряда на время сдвига соседей; настоящие номера начинаются с 1. */
private const val DETACHED_ROW_NUMBER = 0

/** DAO для работы со схемами, их рядами и операциями. */
@Dao
interface PatternDao {
    /** Поток схем по названию. */
    @Query("SELECT * FROM patterns ORDER BY name ASC")
    fun getAllPatternsFlow(): Flow<List<PatternEntity>>

    /** Все схемы по id. */
    @Query("SELECT * FROM patterns ORDER BY id ASC")
    suspend fun getAllPatterns(): List<PatternEntity>

    /** Все ряды. */
    @Query("SELECT * FROM pattern_rows ORDER BY pattern_id ASC, row_number ASC")
    suspend fun getAllRows(): List<PatternRowEntity>

    /** Все операции. */
    @Query("SELECT * FROM pattern_operations ORDER BY pattern_row_id ASC, column_start ASC")
    suspend fun getAllOperations(): List<PatternOperationEntity>

    /**
     * Все операции схемы одним SQL. Не N+1 по рядам.
     *
     * @param patternId Схема-владелец.
     */
    @Query(
        """
        SELECT pattern_operations.* FROM pattern_operations
        INNER JOIN pattern_rows ON pattern_operations.pattern_row_id = pattern_rows.id
        WHERE pattern_rows.pattern_id = :patternId
        ORDER BY pattern_operations.pattern_row_id, pattern_operations.column_start
        """
    )
    suspend fun getAllOperationsForPattern(patternId: Long): List<PatternOperationEntity>

    /** Схема по id или null. */
    @Query("SELECT * FROM patterns WHERE id = :id")
    suspend fun getPatternById(id: Long): PatternEntity?

    /**
     * Вставка схемы. ABORT при конфликте по PK.
     *
     * @return rowId вставленной схемы (при `id = 0` — сгенерированный).
     */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPatternOrThrow(pattern: PatternEntity): Long

    /** Обновление схемы по PK. @return количество затронутых строк. */
    @Update
    suspend fun updatePattern(pattern: PatternEntity): Int

    /** Схема по устойчивому ключу или null. */
    @Query("SELECT * FROM patterns WHERE uuid = :uuid")
    suspend fun getPatternByUuid(uuid: String): PatternEntity?

    /** Даёт схеме [newName], если она ещё называется одним из [oldNames]. */
    @Query("UPDATE patterns SET name = :newName WHERE uuid = :uuid AND name IN (:oldNames) AND name <> :newName")
    suspend fun replaceName(uuid: String, oldNames: List<String>, newName: String)

    /** Вставляет ряды новой схемы. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRowsOrThrow(rows: List<PatternRowEntity>)

    /**
     * Вставка ряда. ABORT при конфликте по PK или по UNIQUE
     * (pattern_id, row_number).
     *
     * @return rowId вставленного ряда (при `id = 0` — сгенерированный).
     */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRowOrThrow(row: PatternRowEntity): Long

    /** Id ряда, занимающего позицию [rowNumber] в схеме, или `null`, если позиция свободна. */
    @Query("SELECT id FROM pattern_rows WHERE pattern_id = :patternId AND row_number = :rowNumber")
    suspend fun getRowIdAtPosition(patternId: Long, rowNumber: Int): Long?

    /** Схема-владелец ряда или `null`, если ряда с таким id нет. */
    @Query("SELECT pattern_id FROM pattern_rows WHERE id = :rowId")
    suspend fun getRowPatternId(rowId: Long): Long?

    /** Обновление ряда по PK. @return количество затронутых строк. */
    @Update
    suspend fun updateRow(row: PatternRowEntity): Int

    /** Ряды схемы по номеру. */
    @Query("SELECT * FROM pattern_rows WHERE pattern_id = :patternId ORDER BY row_number ASC")
    suspend fun getRowsForPattern(patternId: Long): List<PatternRowEntity>

    /**
     * Вставка операции. ABORT при конфликте по композитному PK
     * (pattern_row_id, column_start) или RESTRICT-FK на symbols.
     */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOperationOrThrow(operation: PatternOperationEntity)

    /**
     * Обновление операции по композитному PK.
     *
     * @return количество затронутых строк: 0 — операции не было.
     */
    @Update
    suspend fun updateOperation(operation: PatternOperationEntity): Int

    /**
     * Upsert списка операций для импорта (UPDATE по PK; при 0 — INSERT ABORT).
     * Триггер orphan repeat_code (RAISE ABORT) пробрасывает
     * SQLiteConstraintException наружу — BackupRepositoryImpl мапит
     * её в ValidationError.
     */
    @Transaction
    suspend fun upsertOperations(operations: List<PatternOperationEntity>) {
        for (op in operations) {
            if (updateOperation(op) == 0) insertOperationOrThrow(op)
        }
    }

    /** Число рядов схемы. */
    @Query("SELECT COUNT(*) FROM pattern_rows WHERE pattern_id = :patternId")
    suspend fun getRowCount(patternId: Long): Int

    /** Номер, который получит следующий ряд схемы. */
    @Query("SELECT COALESCE(MAX(row_number), 0) + 1 FROM pattern_rows WHERE pattern_id = :patternId")
    suspend fun getNextRowNumber(patternId: Long): Int

    /** Ряд по id или null. */
    @Query("SELECT * FROM pattern_rows WHERE id = :rowId")
    suspend fun findRow(rowId: Long): PatternRowEntity?

    /** Принадлежит ли ряд схеме. */
    @Query("SELECT EXISTS(SELECT 1 FROM pattern_rows WHERE id = :rowId AND pattern_id = :patternId)")
    suspend fun existsRow(rowId: Long, patternId: Long): Boolean

    /** Меняет номер ряда. */
    @Query("UPDATE pattern_rows SET row_number = :newNumber WHERE id = :rowId")
    suspend fun updateRowNumber(rowId: Long, newNumber: Int): Int

    /** Удаляет операции всех рядов схемы. */
    @Query("DELETE FROM pattern_operations WHERE pattern_row_id IN (SELECT id FROM pattern_rows WHERE pattern_id = :patternId)")
    suspend fun deleteOperationsOfPattern(patternId: Long)

    /** Удаляет схему; ряды, раппорты и свои символы уходят каскадом. */
    @Query("DELETE FROM patterns WHERE id = :patternId")
    suspend fun deletePatternById(patternId: Long): Int

    /**
     * Удаляет схему целиком. Операции — первыми: каскад удаляет свои символы схемы,
     * а символ, на который ссылается операция, база удалить не даёт.
     *
     * @return 0, если схемы не было.
     */
    @Transaction
    suspend fun deletePatternWithContent(patternId: Long): Int {
        deleteOperationsOfPattern(patternId)
        return deletePatternById(patternId)
    }

    /** Удаляет ряд. */
    @Query("DELETE FROM pattern_rows WHERE id = :rowId")
    suspend fun deleteRow(rowId: Long): Int

    /** Сдвигает номера [first]..[last] на [delta], временно делая их отрицательными. */
    @Query(
        "UPDATE pattern_rows SET row_number = -(row_number + :delta) " +
            "WHERE pattern_id = :patternId AND row_number BETWEEN :first AND :last"
    )
    suspend fun shiftToNegative(patternId: Long, first: Int, last: Int, delta: Int): Int

    /** Возвращает номерам после [shiftToNegative] положительный знак. */
    @Query("UPDATE pattern_rows SET row_number = -row_number WHERE pattern_id = :patternId AND row_number < 0")
    suspend fun restoreShiftedNumbers(patternId: Long): Int

    /**
     * Сдвигает номера рядов [first]..[last] на [delta].
     *
     * SQLite проверяет UNIQUE `(pattern_id, row_number)` на каждой строке, а не
     * в конце запроса: сдвиг одним UPDATE натыкается на ещё не сдвинутый ряд.
     * Поэтому номера проходят через свободный отрицательный диапазон.
     */
    @Transaction
    suspend fun shiftRowNumbers(patternId: Long, first: Int, last: Int, delta: Int) {
        shiftToNegative(patternId, first, last, delta)
        restoreShiftedNumbers(patternId)
    }

    /** Переносит [row] на номер [to], сдвигая ряды между ними. */
    @Transaction
    suspend fun moveRow(row: PatternRowEntity, to: Int) {
        val from = row.rowNumber
        updateRowNumber(row.id, DETACHED_ROW_NUMBER)
        if (from < to) {
            shiftRowNumbers(row.patternId, from + 1, to, delta = -1)
        } else {
            shiftRowNumbers(row.patternId, to, from - 1, delta = 1)
        }
        updateRowNumber(row.id, to)
    }

    /** Удаляет ряд и закрывает пропуск в нумерации следующих. */
    @Transaction
    suspend fun deleteRowAndCloseGap(row: PatternRowEntity) {
        deleteRow(row.id)
        shiftRowNumbers(row.patternId, row.rowNumber + 1, Int.MAX_VALUE, delta = -1)
    }

    /** Удаляет операцию в колонке ряда. */
    @Query("DELETE FROM pattern_operations WHERE pattern_row_id = :rowId AND column_start = :columnStart")
    suspend fun deleteOperation(rowId: Long, columnStart: Int): Int

    /** Занятые колонки ряда. */
    @Query("""
        SELECT po.column_start AS columnStart,
               COALESCE(po.column_span_override, s.default_column_span) AS effectiveSpan
        FROM pattern_operations po
        INNER JOIN symbols s ON s.code = po.symbol_code
        WHERE po.pattern_row_id = :rowId
        ORDER BY po.column_start ASC
    """)
    suspend fun getOperationSpansForRow(rowId: Long): List<OperationSpanProjection>
}
