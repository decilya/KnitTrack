package com.knittrack.app.data.local

import androidx.room.*
import com.knittrack.app.data.local.entity.PatternEntity
import com.knittrack.app.data.local.exceptions.ImportRowConflictException
import com.knittrack.app.data.local.entity.PatternRowEntity
import com.knittrack.app.data.local.entity.PatternOperationEntity
import kotlinx.coroutines.flow.Flow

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

    /** Вставляет схему, заменяя при совпадении id. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPattern(pattern: PatternEntity): Long

    /**
     * Вставка схемы. ABORT при конфликте по PK.
     * Используется только внутри [upsertPatterns].
     *
     * @return rowId вставленной схемы (при `id = 0` — сгенерированный).
     */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPatternOrThrow(pattern: PatternEntity): Long

    /** Обновление схемы по PK. @return количество затронутых строк. */
    @Update
    suspend fun updatePattern(pattern: PatternEntity): Int

    /**
     * Upsert списка схем для импорта с remap id при коллизии.
     *
     * - Локальной схемы с таким id нет — INSERT с id из бэкапа.
     * - Есть и это та же схема ([hasSameIdentityAs]) — UPDATE по PK.
     * - Есть, но это другая схема (бэкап с другого устройства) — INSERT
     *   с новым сгенерированным id; локальная схема не затрагивается.
     *
     * Не использует DELETE, поэтому не срабатывают FK CASCADE
     * (pattern_rows, symbols, pattern_repeats) и SET NULL
     * (projects.pattern_id, projects.current_pattern_row_id).
     *
     * @return Карта «id в бэкапе → новый id» только для переназначенных схем.
     */
    @Transaction
    suspend fun upsertPatterns(patterns: List<PatternEntity>): Map<Long, Long> {
        val remapped = mutableMapOf<Long, Long>()
        for (p in patterns) {
            val local = getPatternById(p.id)
            when {
                local == null -> insertPatternOrThrow(p)
                local.hasSameIdentityAs(p) -> updatePattern(p)
                else -> remapped[p.id] = insertPatternOrThrow(p.copy(id = 0L))
            }
        }
        return remapped
    }

    /** Вставляет ряды с заменой. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRows(rows: List<PatternRowEntity>)

    /**
     * Вставка ряда. ABORT при конфликте по PK или по UNIQUE
     * (pattern_id, row_number). Используется только внутри [upsertRows].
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

    /**
     * Upsert списка рядов для импорта с remap id при коллизии.
     *
     * - Ряда с таким id нет — INSERT с id из бэкапа.
     * - Ряд есть в той же схеме — UPDATE по PK.
     * - Ряд с этим id принадлежит другой схеме — INSERT с новым id.
     *
     * Если локальная схема перестроена (D&D-reorder) и позиция
     * (pattern_id, row_number) уже занята другим рядом — бросает
     * [ImportRowConflictException], импорт откатывается целиком.
     * Осознанный fail-fast вместо тихой потери.
     *
     * @return Карта «id в бэкапе → новый id» только для переназначенных рядов.
     * @throws ImportRowConflictException если позиция ряда занята другим рядом.
     */
    @Transaction
    suspend fun upsertRows(rows: List<PatternRowEntity>): Map<Long, Long> {
        val remapped = mutableMapOf<Long, Long>()
        for (r in rows) {
            val occupantId = getRowIdAtPosition(r.patternId, r.rowNumber)
            if (occupantId != null && occupantId != r.id) {
                throw ImportRowConflictException(r.patternId, r.rowNumber)
            }
            val ownerPatternId = getRowPatternId(r.id)
            when {
                ownerPatternId == null -> insertRowOrThrow(r)
                ownerPatternId == r.patternId -> updateRow(r)
                else -> remapped[r.id] = insertRowOrThrow(r.copy(id = 0L))
            }
        }
        return remapped
    }

    /** Ряды схемы по номеру. */
    @Query("SELECT * FROM pattern_rows WHERE pattern_id = :patternId ORDER BY row_number ASC")
    suspend fun getRowsForPattern(patternId: Long): List<PatternRowEntity>

    /** Вставляет операции с заменой. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOperations(operations: List<PatternOperationEntity>)

    /**
     * Вставка операции. ABORT при конфликте по композитному PK
     * (pattern_row_id, column_start) или RESTRICT-FK на symbols.
     * Используется только внутри [upsertOperations].
     */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOperationOrThrow(operation: PatternOperationEntity)

    /**
     * Обновление операции по композитному PK.
     *
     * В отличие от [updateOperation] (8 параметров, только неключевые
     * колонки) обновляет всю сущность через @Update. Используется
     * только внутри [upsertOperations].
     *
     * @return количество затронутых строк.
     */
    @Update
    suspend fun updateOperationEntity(operation: PatternOperationEntity): Int

    /**
     * Upsert списка операций для импорта (UPDATE по PK; при 0 — INSERT ABORT).
     * Триггер orphan repeat_code (RAISE ABORT) пробрасывает
     * SQLiteConstraintException наружу — BackupRepositoryImpl мапит
     * её в ValidationError.
     */
    @Transaction
    suspend fun upsertOperations(operations: List<PatternOperationEntity>) {
        for (op in operations) {
            if (updateOperationEntity(op) == 0) insertOperationOrThrow(op)
        }
    }

    /** Операции ряда по колонке. */
    @Query("SELECT * FROM pattern_operations WHERE pattern_row_id = :rowId ORDER BY column_start ASC")
    suspend fun getOperationsForRow(rowId: Long): List<PatternOperationEntity>

    /**
     * Удаляет операцию по композитному ключу ряда и колонки.
     * @return Количество удаленных строк.
     */
    @Query("SELECT COUNT(*) FROM pattern_rows WHERE pattern_id = :patternId")
    suspend fun getRowCount(patternId: Long): Int

    /** Номер ряда или null. */
    @Query("SELECT row_number FROM pattern_rows WHERE id = :rowId")
    suspend fun getRowNumber(rowId: Long): Int?

    /** Принадлежит ли ряд схеме. */
    @Query("SELECT EXISTS(SELECT 1 FROM pattern_rows WHERE id = :rowId AND pattern_id = :patternId)")
    suspend fun existsRow(rowId: Long, patternId: Long): Boolean

    /** Меняет номер ряда. */
    @Query("UPDATE pattern_rows SET row_number = :newNumber WHERE id = :rowId")
    suspend fun updateRowNumber(rowId: Long, newNumber: Int): Int

    /** Уменьшает номера рядов в диапазоне (old, new]. */
    @Query("UPDATE pattern_rows SET row_number = row_number - 1 WHERE pattern_id = :patternId AND row_number > :oldNumber AND row_number <= :newNumber")
    suspend fun shiftRowNumbersDown(patternId: Long, oldNumber: Int, newNumber: Int): Int

    /** Увеличивает номера рядов в диапазоне [new, old). */
    @Query("UPDATE pattern_rows SET row_number = row_number + 1 WHERE pattern_id = :patternId AND row_number >= :newNumber AND row_number < :oldNumber")
    suspend fun shiftRowNumbersUp(patternId: Long, newNumber: Int, oldNumber: Int): Int


    /** Удаляет ряд. */
    @Query("DELETE FROM pattern_rows WHERE id = :rowId")
    suspend fun deleteRow(rowId: Long): Int

    /** Удаляет операцию в колонке ряда. */
    @Query("DELETE FROM pattern_operations WHERE pattern_row_id = :rowId AND column_start = :columnStart")
    suspend fun deleteOperation(rowId: Long, columnStart: Int): Int

    /**
     * Обновляет параметры существующей операции.
     * Не меняет первичный ключ (pattern_row_id, column_start).
     * 
     * @return Количество обновленных строк (0, если операции не было).
     */
    @Suppress("LongParameterList")
    @Query(
        """
        UPDATE pattern_operations
        SET symbol_code = :symbolCode,
            back_symbol_code = :backSymbolCode,
            color_hex = :colorHex,
            column_span_override = :columnSpanOverride,
            row_span_override = :rowSpanOverride,
            repeat_code = :repeatCode
        WHERE pattern_row_id = :rowId AND column_start = :columnStart
        """
    )
    suspend fun updateOperation(
        rowId: Long,
        columnStart: Int,
        symbolCode: String,
        backSymbolCode: String?,
        colorHex: String?,
        columnSpanOverride: Int?,
        rowSpanOverride: Int?,
        repeatCode: String?
    ): Int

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

/**
 * Совпадает ли схема из бэкапа с локальной при одинаковом id: имя, техника
 * и направление. Иначе это другая схема, случайно получившая тот же id.
 */
private fun PatternEntity.hasSameIdentityAs(other: PatternEntity): Boolean =
    name == other.name && technique == other.technique && direction == other.direction
