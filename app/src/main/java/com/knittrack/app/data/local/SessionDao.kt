package com.knittrack.app.data.local

import androidx.room.*
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.data.local.entity.SessionEntity
import com.knittrack.app.data.local.exceptions.ProjectNotFoundException

/**
 * Интерфейс доступа к данным (DAO) для сущности Session.
 *
 * Содержит типобезопасные SQL-запросы для CRUD-операций.
 * Все имена колонок в @Query строго соответствуют @ColumnInfo в SessionEntity
 * (snake_case).
 *
 * UPDATE-методы возвращают Int (rows affected), чтобы репозиторий мог
 * различить "обновил 1 строку" и "id не найден".
 */
@Dao
interface SessionDao {

    /** Вставка сессии; конфликт по id или uuid — исключение. @return id новой строки. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: SessionEntity): Long

    /** Сессия по устойчивому ключу или null. */
    @Query("SELECT * FROM sessions WHERE uuid = :uuid")
    suspend fun findByUuid(uuid: String): SessionEntity?

    /** Сессия проекта, начатая в этот момент, или null: так узнаются записи бэкапа без uuid. */
    @Query("SELECT * FROM sessions WHERE project_id = :projectId AND start_time = :startTimestamp LIMIT 1")
    suspend fun findByStart(projectId: Long, startTimestamp: Long): SessionEntity?

    /**
     * Обновление сессии по id.
     *
     * Если строки с таким id нет, вставки не будет, вернётся 0. Для create-пути использовать
     * [insertSessionAndIncrementProjectTotals].
     *
     * @return количество затронутых строк: 1 — обновлено, 0 — id не найден.
     */
    @Update
    suspend fun updateSession(session: SessionEntity): Int

    /** Разовый запрос сессий проекта, сначала новые. */
    @Query("SELECT * FROM sessions WHERE project_id = :projectId ORDER BY start_time DESC")
    suspend fun getSessionsByProjectId(projectId: Long): List<SessionEntity>

    /** Разовый запрос всех сессий. */
    @Query("SELECT * FROM sessions")
    suspend fun getAllSessions(): List<SessionEntity>

    /** Сколько сессий во всех проектах. */
    @Query("SELECT COUNT(*) FROM sessions")
    suspend fun countSessions(): Int

    /** Сессия по id или null. */
    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun getSessionById(id: Long): SessionEntity?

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

    /** Пересчитывает итоги одного проекта из его сессий и поправки. */
    @Query("""
        UPDATE projects
        SET ${ProjectDao.TOTALS_FROM_SESSIONS},
            updated_at = :updatedAt,
            sync_status = :pendingStatus
        WHERE id = :projectId
    """)
    suspend fun recomputeProjectTotals(
        projectId: Long,
        updatedAt: Long,
        pendingStatus: String = SyncStatus.PENDING.name
    ): Int

    /** Удаление сессии по id. @return 1 — удалена, 0 — id не найден. */
    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long): Int

    /**
     * Заменяет сессию и пересчитывает итоги проекта одной транзакцией.
     *
     * @return false, если сессии уже нет.
     */
    @Transaction
    suspend fun updateSessionAndProjectTotals(session: SessionEntity): Boolean {
        val previous = getSessionById(session.id) ?: return false
        updateSession(session)
        recomputeProjectTotals(previous.projectId, session.updatedAt)
        return true
    }

    /**
     * Удаляет сессию и пересчитывает итоги проекта одной транзакцией.
     *
     * @return false, если сессии уже нет.
     */
    @Transaction
    suspend fun deleteSessionAndProjectTotals(id: Long, updatedAt: Long): Boolean {
        val session = getSessionById(id) ?: return false
        deleteSessionById(id)
        recomputeProjectTotals(session.projectId, updatedAt)
        return true
    }
}
