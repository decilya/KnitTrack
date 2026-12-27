package com.knittrack.app.data.local

import androidx.room.*
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.data.local.entity.SessionEntity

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

    /** Обновление сессии по id. @return 1 — обновлено, 0 — id не найден. */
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

    /** Добавляет сессию и пересчитывает итоги её проекта; @return id сессии. */
    @Transaction
    suspend fun insertSessionAndProjectTotals(session: SessionEntity): Long {
        val sessionId = insertSession(session)
        recomputeProjectTotals(session.projectId, session.updatedAt)
        return sessionId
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
     * @return 0, если сессии уже нет.
     */
    @Transaction
    suspend fun updateSessionAndProjectTotals(session: SessionEntity): Int {
        val previous = getSessionById(session.id) ?: return 0
        val updated = updateSession(session)
        recomputeProjectTotals(previous.projectId, session.updatedAt)
        return updated
    }

    /**
     * Удаляет сессию и пересчитывает итоги проекта одной транзакцией.
     *
     * @return 0, если сессии уже нет.
     */
    @Transaction
    suspend fun deleteSessionAndProjectTotals(id: Long, updatedAt: Long): Int {
        val session = getSessionById(id) ?: return 0
        val deleted = deleteSessionById(id)
        recomputeProjectTotals(session.projectId, updatedAt)
        return deleted
    }
}
