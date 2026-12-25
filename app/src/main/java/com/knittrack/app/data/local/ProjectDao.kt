package com.knittrack.app.data.local

import androidx.room.*
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.data.local.entity.ProjectEntity
import com.knittrack.app.data.local.entity.ProjectWithCurrentRowNumber
import kotlinx.coroutines.flow.Flow

/**
 * DAO для работы с таблицей projects.
 *
 * Все UPDATE-методы возвращают Int (rows affected), чтобы репозиторий мог
 * различить "обновил 1 строку" и "обновил 0 строк = записи нет".
 */
@Dao
interface ProjectDao {

    /** Реактивный поток всех проектов, сначала новые. */
    @Query("$BASE_PROJECT_QUERY ORDER BY p.created_at DESC")
    fun getAllProjectsFlow(): Flow<List<ProjectWithCurrentRowNumber>>

    /** Разовый запрос всех проектов, сначала новые. */
    @Query("$BASE_PROJECT_QUERY ORDER BY p.created_at DESC")
    suspend fun getAllProjects(): List<ProjectWithCurrentRowNumber>

    /** Запрос проекта по id. null — если не найден. */
    @Query("$BASE_PROJECT_QUERY WHERE p.id = :projectId")
    suspend fun getProjectById(projectId: Long): ProjectWithCurrentRowNumber?

    /** Вставка проекта. REPLACE как upsert. @return id новой строки. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity): Long

    /**
     * Вставка проекта. ABORT при конфликте по PK.
     * Используется только внутри [upsertProjects].
     */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProjectOrThrow(project: ProjectEntity): Long

    /**
     * Upsert списка проектов для импорта (UPDATE по PK; при 0 — INSERT ABORT).
     *
     * Не использует DELETE, поэтому не срабатывает FK CASCADE
     * (sessions.project_id -> projects ON DELETE CASCADE): сессии
     * проектов, существующих в бэкапе, сохраняются. Семантика — merge:
     * поля сущностей из бэкапа перезаписываются, сущности вне бэкапа
     * не страдают.
     */
    @Transaction
    suspend fun upsertProjects(projects: List<ProjectEntity>) {
        for (p in projects) {
            if (updateProject(p) == 0) insertProjectOrThrow(p)
        }
    }

    /**
     * Обновление проекта по id.
     *
     * @return количество затронутых строк: 1 — обновлено, 0 — id не найден.
     */
    @Update
    suspend fun updateProject(project: ProjectEntity): Int

    /**
     * Удаляет проект по id без предварительного чтения.
     * FK CASCADE на sessions выполняется на уровне БД.
     *
     * @return количество затронутых строк: 1 — удалено, 0 — записи не было.
     *   Репозиторий трактует 0 как NotFoundError. Идемпотентность —
     *   на уровне вызывающего кода.
     */
    @Query("UPDATE projects SET current_pattern_row_id = NULL, current_stitch = 0 WHERE current_pattern_row_id = :rowId")
    suspend fun clearProgressForRow(rowId: Long): Int

    /** Удаляет проект. */
    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: Long): Int

    /**
     * Обновление статуса синхронизации проекта.
     *
     * @param status Строковое имя статуса (обычно SyncStatus.name).
     * @return количество затронутых строк: 1 — обновлено, 0 — id не найден.
     */
    @Query("UPDATE projects SET sync_status = :status WHERE id = :projectId")
    suspend fun updateSyncStatus(projectId: Long, status: String): Int

    /**
     * Атомарный инкремент total_time_seconds + updated_at + PENDING.
     *
     * @param pendingStatus Строковое имя статуса синхронизации (обычно
     *   SyncStatus.PENDING.name). Параметризовано, чтобы переименование
     *   enum-константы ловилось компилятором, а не тихо уезжало в данные.
     * @return количество затронутых строк: 1 — обновлено, 0 — id не найден.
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

    /** Сохраняет текущий ряд и петлю. */
    @Query("""
        UPDATE projects
        SET current_pattern_row_id = :currentPatternRowId,
            current_stitch = :currentStitch,
            updated_at = :updatedAt,
            sync_status = :pendingStatus
        WHERE id = :projectId
    """)
    suspend fun updateProjectProgress(
        projectId: Long,
        currentPatternRowId: Long?,
        currentStitch: Int,
        updatedAt: Long,
        pendingStatus: String = SyncStatus.PENDING.name
    ): Int

    /**
     * Пересчитывает total_time_seconds и total_rows из SUM(sessions)
     * для всех проектов. Возвращает количество обновлённых строк.
     *
     * Используется после импорта бэкапа: бэкап перезаписывает totals
     * значениями на момент экспорта, которые могут расходиться с
     * актуальной суммой сессий (сессии новее бэкапа, бэкап старше).
     */
    @Query("""
        UPDATE projects
        SET total_time_seconds = COALESCE(
                (SELECT SUM(duration_seconds) FROM sessions WHERE sessions.project_id = projects.id), 0),
            total_rows = COALESCE(
                (SELECT SUM(row_count) FROM sessions WHERE sessions.project_id = projects.id), 0)
    """)
    suspend fun recomputeTotalsFromSessions(): Int

    /** Общая часть запросов проектов. */
    companion object {
        private const val BASE_PROJECT_QUERY =
            "SELECT p.*, pr.row_number AS derived_current_row_number " +
                "FROM projects p " +
                "LEFT JOIN pattern_rows pr ON pr.id = p.current_pattern_row_id"
    }
}
