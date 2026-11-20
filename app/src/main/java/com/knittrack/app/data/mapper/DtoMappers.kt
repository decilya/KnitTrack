package com.knittrack.app.data.mapper

import com.knittrack.app.domain.entity.ProjectId

import com.knittrack.app.domain.entity.SessionId

import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.data.dto.ProjectDto
import com.knittrack.app.data.dto.SessionDto
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.StitchCount
import com.knittrack.app.domain.entity.Session

/**
 * Мапперы Domain ↔ DTO для сериализации в JSON.
 *
 * Отдельный слой от Entity↔Domain мапперов:
 * - EntityMappers — Domain ↔ Room (структура таблиц),
 * - DtoMappers — Domain ↔ JSON (формат бэкапа).
 *
 * DTO знают про Domain, Domain не знает ни про Entity, ни про DTO.
 * Value Objects и enum разворачиваются в примитивы для стабильного JSON.
 */

/**
 * Project → ProjectDto. Category и syncStatus сериализуются через name,
 * чтобы JSON содержал стабильные имена enum.
 */
fun Project.toDto(): ProjectDto = ProjectDto(
    id = id.value,
    name = name.value,
    category = category.name,
    createdAt = createdAt,
    totalTimeSeconds = totalTimeSeconds.seconds,
    totalRows = totalRows.value,
    targetRowCount = targetRowCount?.value,
    patternId = patternId?.value,
    currentPatternRowId = currentPatternRowId?.value,
    currentStitch = currentStitch.value,
    updatedAt = updatedAt,
    syncStatus = syncStatus.name
)

/**
 * ProjectDto → Project. Все поля парсятся безопасно с fallback:
 * неизвестная категория → OTHER, пустое имя → DEFAULT,
 * отрицательное время → ZERO, неизвестный syncStatus → PENDING.
 */
fun ProjectDto.toDomain(): Project = Project(
    id = ProjectId.createOrNull(id) ?: ProjectId.ZERO,
    name = ProjectName.createOrDefault(name),
    category = Category.fromNameOrDefault(category),
    createdAt = createdAt,
    totalTimeSeconds = Duration.createOrNull(totalTimeSeconds) ?: Duration.ZERO,
    totalRows = RowCount.createOrDefault(totalRows),
    targetRowCount = targetRowCount?.let { RowCount.createOrDefault(it) },
    patternId = patternId?.let { PatternId.createOrNull(it) },
    currentRowNumber = RowCount.ZERO,  // derived через LEFT JOIN при чтении из БД (v10 3NF)
    currentPatternRowId = currentPatternRowId?.let { PatternRowId.createOrNull(it) },
    currentStitch = StitchCount.createOrDefault(currentStitch),
    updatedAt = updatedAt,
    syncStatus = SyncStatus.fromNameOrDefault(syncStatus)
)

/**
 * Session → SessionDto. Duration и syncStatus разворачиваются в примитивы.
 */
fun Session.toDto(): SessionDto = SessionDto(
    id = id.value,
    projectId = projectId.value,
    startTimestamp = startTimestamp,
    endTimestamp = endTimestamp,
    durationSeconds = durationSeconds.seconds,
    rowCount = rowCount.value,
    updatedAt = updatedAt,
    syncStatus = syncStatus.name
)

/**
 * SessionDto → Session. Длительность и статус — через безопасный fallback.
 */
fun SessionDto.toDomain(): Session = Session(
    id = SessionId.createOrNull(id) ?: SessionId.ZERO,
    projectId = ProjectId.createOrNull(projectId) ?: ProjectId.ZERO,
    startTimestamp = startTimestamp,
    endTimestamp = endTimestamp,
    durationSeconds = Duration.createOrNull(durationSeconds) ?: Duration.ZERO,
    rowCount = RowCount.createOrNull(rowCount) ?: RowCount.ZERO,
    updatedAt = updatedAt,
    syncStatus = SyncStatus.fromNameOrDefault(syncStatus)
)

/**
 * Очищает ссылки на схему для старых версий бэкапа.
 *
 * Старый бэкап не содержит рядов. Триггер требует номер 0, если ряда нет.
 * Используется при импорте версий < 1.3.
 */
fun ProjectDto.withoutPatternLink(): ProjectDto = copy(
    patternId = null,
    currentPatternRowId = null,
    // Триггер D (v8) блокирует current_stitch > 0 при current_pattern_row_id IS NULL.
    // Старый бэкап (v1.2) хранил currentStitch, но не currentPatternRowId —
    // без сброса stitch импорт падал бы с SQLiteConstraintException.
    currentStitch = 0
)
