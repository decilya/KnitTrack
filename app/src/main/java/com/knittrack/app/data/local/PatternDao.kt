package com.knittrack.app.data.local

import androidx.room.Transaction
import androidx.room.*
import com.knittrack.app.data.local.entity.PatternEntity
import com.knittrack.app.domain.model.PatternImport
import com.knittrack.app.data.local.exceptions.ImportRowConflictException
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

    /** Схема по устойчивому ключу или null. */
    @Query("SELECT * FROM patterns WHERE uuid = :uuid")
    suspend fun getPatternByUuid(uuid: String): PatternEntity?

    /**
     * Сохраняет схемы бэкапа. С uuid схема узнаётся только по нему; без uuid
     * (бэкап до 1.4) — по совпадению id, названия, техники и направления.
     */
    @Transaction
    suspend fun upsertPatterns(patterns: List<ImportedPatternEntity>): PatternImport {
        val remapped = mutableMapOf<Long, Long>()
        val matched = mutableSetOf<Long>()
        for ((pattern, hasBackupUuid) in patterns) {
            val sameUuid = if (hasBackupUuid) getPatternByUuid(pattern.uuid) else null
            val localId = sameUuid?.let { updateKnownPattern(pattern, it) }
                ?: saveUnknownPattern(pattern, hasBackupUuid)
            if (sameUuid != null) matched += localId
            if (localId != pattern.id) remapped[pattern.id] = localId
        }
        return PatternImport(remapped, matched)
    }

    /** Обновляет схему, найденную по uuid, сохраняя локальный id. */
    private suspend fun updateKnownPattern(incoming: PatternEntity, local: PatternEntity): Long {
        updatePattern(incoming.copy(id = local.id))
        return local.id
    }

    /** Вставляет схему, не найденную по uuid; возвращает локальный id. */
    private suspend fun saveUnknownPattern(incoming: PatternEntity, hasBackupUuid: Boolean): Long {
        val local = getPatternById(incoming.id)
        return when {
            local == null -> insertPatternOrThrow(incoming)
            !hasBackupUuid && local.hasSameIdentityAs(incoming) -> {
                updatePattern(incoming.copy(uuid = local.uuid))
                local.id
            }
            else -> insertPatternOrThrow(incoming.copy(id = 0L))
        }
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
    suspend fun upsertRows(
        rows: List<PatternRowEntity>,
        matchByNumber: Set<Long> = emptySet()
    ): Map<Long, Long> {
        val remapped = mutableMapOf<Long, Long>()
        for (row in rows) {
            val localId = saveRow(row, row.patternId in matchByNumber)
            if (localId != row.id) remapped[row.id] = localId
        }
        return remapped
    }

    /** Сохраняет ряд бэкапа и возвращает его локальный id. */
    private suspend fun saveRow(row: PatternRowEntity, matchByNumber: Boolean): Long {
        val occupantId = getRowIdAtPosition(row.patternId, row.rowNumber)
        if (occupantId != null && occupantId != row.id) {
            if (!matchByNumber) throw ImportRowConflictException(row.patternId, row.rowNumber)
            updateRow(row.copy(id = occupantId))
            return occupantId
        }
        val ownerPatternId = getRowPatternId(row.id)
        return when (ownerPatternId) {
            null -> insertRowOrThrow(row)
            row.patternId -> {
                updateRow(row)
                row.id
            }
            else -> insertRowOrThrow(row.copy(id = 0L))
        }
    }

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

    /** Ряд по id или null. */
    @Query("SELECT * FROM pattern_rows WHERE id = :rowId")
    suspend fun findRow(rowId: Long): PatternRowEntity?

    /** Номер ряда или null. */
    @Query("SELECT row_number FROM pattern_rows WHERE id = :rowId")
    suspend fun getRowNumber(rowId: Long): Int?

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

/**
 * Совпадает ли схема из бэкапа с локальной при одинаковом id: имя, техника
 * и направление. Иначе это другая схема, случайно получившая тот же id.
 */
private fun PatternEntity.hasSameIdentityAs(other: PatternEntity): Boolean =
    name == other.name && technique == other.technique && direction == other.direction
