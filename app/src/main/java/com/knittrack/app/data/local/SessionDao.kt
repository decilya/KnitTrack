package com.knittrack.app.data.local

import androidx.room.*
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.data.local.entity.SessionEntity
import com.knittrack.app.data.local.exceptions.ProjectNotFoundException
import com.knittrack.app.domain.entity.DailyStat
import kotlinx.coroutines.flow.Flow

private const val MILLIS_IN_A_DAY = 24 * 60 * 60 * 1000L

/**
 * Интерфейс доступа к данным (DAO) для сущности Session.
 *
 * Содержит типобезопасные SQL-запросы для CRUD-операций и агрегации статистики.
 * Все имена колонок в @Query строго соответствуют @ColumnInfo в SessionEntity
 * (snake_case).
 *
 * UPDATE-методы возвращают Int (rows affected), чтобы репозиторий мог
 * различить "обновил 1 строку" и "id не найден".
 */
@Dao
interface SessionDao {

    /** Вставка сессии. REPLACE как upsert. @return id новой строки. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: SessionEntity): Long

    /**
     * Вставка сессии. ABORT при конфликте по PK.
     * Используется только внутри [upsertSessions].
     */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSessionOrThrow(session: SessionEntity): Long

    /**
     * Upsert списка сессий для импорта (UPDATE по PK; при 0 — INSERT ABORT).
     *
     * Не использует DELETE, поэтому сессии, созданные локально после
     * экспорта бэкапа, сохраняются. Семантика — merge: сессии из бэкапа
     * перезаписываются, сессии вне бэкапа не страдают.
     */
    @Transaction
    suspend fun upsertSessions(sessions: List<SessionEntity>) {
        for (s in sessions) {
            if (updateSession(s) == 0) insertSessionOrThrow(s)
        }
    }

    /**
     * Обновление сессии по id.
     *
     * Отличается от [insertSession] с REPLACE: если строки с таким id нет —
     * вставки не будет, вернётся 0. Для create-пути использовать
     * [insertSessionAndIncrementProjectTotals].
     *
     * @return количество затронутых строк: 1 — обновлено, 0 — id не найден.
     */
    @Update
    suspend fun updateSession(session: SessionEntity): Int

    /** Реактивный поток сессий проекта, сначала новые. */
    @Query("SELECT * FROM sessions WHERE project_id = :projectId ORDER BY start_time DESC")
    fun getSessionsByProjectIdFlow(projectId: Long): Flow<List<SessionEntity>>

    /** Разовый запрос сессий проекта, сначала новые. */
    @Query("SELECT * FROM sessions WHERE project_id = :projectId ORDER BY start_time DESC")
    suspend fun getSessionsByProjectId(projectId: Long): List<SessionEntity>

    /** Разовый запрос всех сессий. */
    @Query("SELECT * FROM sessions")
    suspend fun getAllSessions(): List<SessionEntity>

    /** Сессия по id или null. */
    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun getSessionById(id: Long): SessionEntity?

    /** Удаляет сессию. */
    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long): Int

    /** Вычитает время и ряды из итогов проекта, не опускаясь ниже нуля. */
    @Query("""
        UPDATE projects
        SET total_time_seconds = MAX(0, total_time_seconds - :durationSeconds),
            total_rows = MAX(0, total_rows - :rows),
            updated_at = :updatedAt,
            sync_status = :pendingStatus
        WHERE id = :projectId
    """)
    suspend fun decrementProjectTotals(
        projectId: Long,
        durationSeconds: Long,
        rows: Int,
        updatedAt: Long,
        pendingStatus: String = SyncStatus.PENDING.name
    ): Int

    /** Разовый запрос сессий со статусом PENDING. */
    @Query("SELECT * FROM sessions WHERE sync_status = 'PENDING'")
    suspend fun getPendingSessions(): List<SessionEntity>

    /**
     * Обновление статуса синхронизации сессии.
     *
     * @return количество затронутых строк: 1 — обновлено, 0 — id не найден.
     */
    @Query("UPDATE sessions SET sync_status = :status WHERE id = :sessionId")
    suspend fun updateSyncStatus(sessionId: Long, status: String): Int

    /** Агрегация статистики по дням для проекта. */
    @Query("""
        SELECT
            (start_time / $MILLIS_IN_A_DAY) * $MILLIS_IN_A_DAY AS dayTimestamp,
            SUM(duration_seconds) AS totalSeconds
        FROM sessions
        WHERE project_id = :projectId
        GROUP BY dayTimestamp
        ORDER BY dayTimestamp DESC
    """)
    suspend fun getDailyStats(projectId: Long): List<DailyStat>

    /**
     * Внутренний метод для обновления общего времени проекта.
     * Используется исключительно внутри атомарной транзакции
     * [insertSessionAndIncrementProjectTotals].
     *
     * @param pendingStatus Строковое имя статуса синхронизации (обычно
     *   SyncStatus.PENDING.name). Параметризовано, чтобы переименование
     *   enum-константы ловилось компилятором.
     * @return количество затронутых строк: 1 — обновлено, 0 — проекта нет.
     */
    @Query("""
        UPDATE projects
        SET total_time_seconds = total_time_seconds + :durationSeconds,
            total_rows = total_rows + :rows,
            updated_at = :updatedAt,
            sync_status = :pendingStatus
        WHERE id = :projectId
    """)
    suspend fun incrementProjectTotals(
        projectId: Long,
        durationSeconds: Long,
        rows: Int,
        updatedAt: Long,
        pendingStatus: String = SyncStatus.PENDING.name
    ): Int

    /**
     * Атомарно добавляет сессию и обновляет время соответствующего проекта
     * в одной транзакции.
     *
     * @Transaction гарантирует: либо обе операции, либо ни одной. Если
     * падение на обновлении total_time — сессия тоже не сохранится.
     *
     * @param session Сущность сессии.
     * @param durationSeconds Длительность для инкремента времени проекта.
     * @param updatedAt Метка обновления.
     * @return id новой строки сессии.
     */
    @Transaction
    suspend fun insertSessionAndIncrementProjectTotals(
        session: SessionEntity,
        durationSeconds: Long,
        updatedAt: Long
    ): Long {
        val newRowId = insertSession(session)
        val rows = incrementProjectTotals(session.projectId, durationSeconds, session.rowCount, updatedAt)
        if (rows != 1) throw ProjectNotFoundException(session.projectId)
        return newRowId
    }

    /** Атомарно удаляет сессию и уменьшает итоги проекта. */
    @Transaction
    suspend fun deleteSessionAndDecrementProjectTotals(
        sessionId: Long,
        updatedAt: Long
    ) {
        val session = getSessionById(sessionId)
            ?: throw NoSuchElementException("Сессия id=$sessionId не найдена")

        val rows = deleteSessionById(sessionId)
        if (rows != 1) throw IllegalStateException("Сессия id=$sessionId не удалилась")

        val projectRows = decrementProjectTotals(
            projectId = session.projectId,
            durationSeconds = session.durationSeconds,
            rows = session.rowCount,
            updatedAt = updatedAt
        )
        if (projectRows != 1) throw IllegalStateException("Проект id=${session.projectId} не найден при декременте")
    }
}
