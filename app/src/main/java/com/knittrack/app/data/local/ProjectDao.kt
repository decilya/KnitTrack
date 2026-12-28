package com.knittrack.app.data.local

import com.knittrack.app.data.local.entity.ProjectDetailsUpdate
import com.knittrack.app.data.local.entity.ProjectRowsUpdate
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

    /** Вставка проекта; конфликт по id или uuid — исключение. @return id новой строки. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProject(project: ProjectEntity): Long

    /** Проект по устойчивому ключу или null. */
    @Query("SELECT * FROM projects WHERE uuid = :uuid")
    suspend fun findByUuid(uuid: String): ProjectEntity?

    /** Проект, созданный в этот момент под этим именем, или null: так узнаются записи бэкапа без uuid. */
    @Query("SELECT * FROM projects WHERE created_at = :createdAt AND name = :name LIMIT 1")
    suspend fun findByCreation(createdAt: Long, name: String): ProjectEntity?

    /** Занят ли id. */
    @Query("SELECT EXISTS(SELECT 1 FROM projects WHERE id = :id)")
    suspend fun exists(id: Long): Boolean

    /**
     * Обновление проекта по id.
     *
     * @return количество затронутых строк: 1 — обновлено, 0 — id не найден.
     */
    @Update
    suspend fun updateProject(project: ProjectEntity): Int

    /** Меняет сведения о проекте. @return 0, если проекта нет. */
    @Update(entity = ProjectEntity::class)
    suspend fun updateDetails(details: ProjectDetailsUpdate): Int

    /** Отвязывает схему от всех проектов и сбрасывает место в ней; счётчики рядов остаются. */
    @Query("""
        UPDATE projects
        SET pattern_id = NULL,
            current_pattern_row_id = NULL,
            current_stitch = 0,
            updated_at = :updatedAt,
            sync_status = :pendingStatus
        WHERE pattern_id = :patternId
    """)
    suspend fun detachPattern(patternId: Long, updatedAt: Long, pendingStatus: String = SyncStatus.PENDING.name): Int

    /** Сбрасывает прогресс проектов, остановившихся на ряду, который сейчас удалят. */
    @Query("""
        UPDATE projects
        SET current_pattern_row_id = NULL,
            current_stitch = 0,
            updated_at = :updatedAt,
            sync_status = :pendingStatus
        WHERE current_pattern_row_id = :rowId
    """)
    suspend fun clearProgressForRow(rowId: Long, updatedAt: Long, pendingStatus: String = SyncStatus.PENDING.name): Int

    /** Удаляет проект вместе с сессиями (FK CASCADE). @return 0, если проекта не было. */
    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: Long): Int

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

    /** Меняет схему и сбрасывает место в ней. @return 0, если проекта нет. */
    @Query("""
        UPDATE projects
        SET pattern_id = :patternId,
            current_pattern_row_id = NULL,
            current_stitch = 0,
            updated_at = :updatedAt,
            sync_status = :pendingStatus
        WHERE id = :projectId
    """)
    suspend fun attachPattern(
        projectId: Long,
        patternId: Long?,
        updatedAt: Long,
        pendingStatus: String = SyncStatus.PENDING.name
    ): Int

    /** Ставит число рядов через поправку к сумме сессий и повтор узора. @return 0, если проекта нет. */
    @Query("""
        UPDATE projects
        SET row_correction = row_correction + :rows - total_rows,
            total_rows = :rows,
            repeat_rows = :repeatRows,
            updated_at = :updatedAt,
            sync_status = :pendingStatus
        WHERE id = :projectId
    """)
    suspend fun setRows(
        projectId: Long,
        rows: Int,
        repeatRows: Int?,
        updatedAt: Long,
        pendingStatus: String = SyncStatus.PENDING.name
    ): Int

    /** Ставит число рядов, повтор и место в схеме одной транзакцией. @return 0, если проекта нет. */
    @Transaction
    suspend fun setRowsAndProgress(update: ProjectRowsUpdate, updatedAt: Long): Int {
        updateProjectProgress(update.projectId, update.currentPatternRowId, update.currentStitch, updatedAt)
        return setRows(update.projectId, update.rows, update.repeatRows, updatedAt)
    }

    /**
     * Пересчитывает итоги всех проектов из их сессий и поправок. Возвращает количество обновлённых строк.
     *
     * Используется после импорта бэкапа: его итоги могут расходиться с суммой
     * сессий, если на телефоне есть сессии новее.
     */
    @Query("UPDATE projects SET $TOTALS_FROM_SESSIONS")
    suspend fun recomputeTotalsFromSessions(): Int

    /** Общая часть запросов проектов. */
    companion object {
        private const val SESSION_ROWS =
            "COALESCE((SELECT SUM(row_count) FROM sessions WHERE sessions.project_id = projects.id), 0)"

        /** Итоги проекта из сессий. Поправка убавляет не больше, чем связано: итог не уходит ниже нуля. */
        const val TOTALS_FROM_SESSIONS =
            "total_time_seconds = COALESCE(" +
                "(SELECT SUM(duration_seconds) FROM sessions WHERE sessions.project_id = projects.id), 0), " +
                "row_correction = MAX(row_correction, -$SESSION_ROWS), " +
                "total_rows = MAX($SESSION_ROWS + row_correction, 0)"

        private const val BASE_PROJECT_QUERY =
            "SELECT p.*, pr.row_number AS derived_current_row_number " +
                "FROM projects p " +
                "LEFT JOIN pattern_rows pr ON pr.id = p.current_pattern_row_id"
    }
}
