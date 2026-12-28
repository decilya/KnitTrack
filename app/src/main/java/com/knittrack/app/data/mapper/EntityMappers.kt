package com.knittrack.app.data.mapper

import com.knittrack.app.domain.entity.KnittingProgress
import com.knittrack.app.domain.entity.ProjectTotals
import com.knittrack.app.domain.entity.RecordMetadata
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectUuid
import com.knittrack.app.domain.entity.SessionId
import com.knittrack.app.domain.entity.SessionUuid
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.data.local.entity.ProjectEntity
import com.knittrack.app.data.local.entity.ProjectWithCurrentRowNumber
import com.knittrack.app.data.local.entity.SessionEntity
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.RowRepeat
import com.knittrack.app.domain.entity.StitchCount
import com.knittrack.app.domain.entity.Session

/**
 * Маппер [ProjectEntity] (Data слой) в [Project] (Domain слой).
 *
 * Категория, имя и длительность восстанавливаются безопасно с fallback:
 * неизвестная категория → [Category.OTHER], пустое имя → [ProjectName.DEFAULT],
 * отрицательное время → [Duration.ZERO], неизвестный syncStatus → [SyncStatus.PENDING].
 */
private fun ProjectEntity.toDomainBase(): Project = Project(
    id = ProjectId.createOrNull(id) ?: ProjectId.ZERO,
    name = ProjectName.createOrDefault(name),
    category = Category.fromNameOrDefault(category),
    metadata = RecordMetadata(
        createdAt = createdAt,
        updatedAt = updatedAt,
        syncStatus = SyncStatus.fromNameOrDefault(syncStatus)
    ),
    progress = KnittingProgress(
        patternId = patternId?.let { PatternId.createOrNull(it) },
        currentPatternRowId = currentPatternRowId?.let { PatternRowId.createOrNull(it) },
        currentStitch = StitchCount.createOrDefault(currentStitch)
    ),
    totals = ProjectTotals(
        time = Duration.createOrNull(totalTimeSeconds) ?: Duration.ZERO,
        rows = RowCount.createOrDefault(totalRows),
        targetRows = targetRowCount?.let { RowCount.createOrDefault(it) },
        rowCorrection = rowCorrection,
        repeat = repeatRows?.let(RowRepeat::createOrNull)
    ),
    uuid = ProjectUuid.createOrNull(uuid)
)

/**
 * Маппер [Project] (Domain слой) в [ProjectEntity] (Data слой).
 * Value Objects и enum разворачиваются в примитивы для SQLite.
 *
 * @throws IllegalArgumentException если у проекта нет uuid: подставленный здесь сменил бы запись.
 */
fun Project.toEntity(): ProjectEntity = ProjectEntity(
    id = id.value,
    name = name.value,
    category = category.name,
    createdAt = metadata.createdAt,
    totalTimeSeconds = totals.time.seconds,
    totalRows = totals.rows.value,
    targetRowCount = totals.targetRows?.value,
    rowCorrection = totals.rowCorrection,
    repeatRows = totals.repeat?.rows,
    patternId = progress.patternId?.value,
    currentPatternRowId = progress.currentPatternRowId?.value,
    currentStitch = progress.currentStitch.value,
    updatedAt = metadata.updatedAt,
    syncStatus = metadata.syncStatus.name,
    uuid = requireNotNull(uuid) { "У проекта нет uuid" }.value
)


/**
 * Маппер [ProjectWithCurrentRowNumber] (Data projection) в [Project] (Domain).
 *
 * currentRowNumber — derived из `pattern_rows.row_number` через LEFT JOIN.
 * null (нет current_pattern_row_id) → [RowCount.ZERO].
 */
fun ProjectWithCurrentRowNumber.toDomain(): Project =
    project.toDomainBase().let { base ->
        base.copy(
            progress = base.progress.copy(
                currentRowNumber = derivedCurrentRowNumber?.let(RowCount::createOrDefault) ?: RowCount.ZERO
            )
        )
    }

/**
 * Маппер [SessionEntity] (Data слой) в [Session] (Domain слой).
 * ВАЖНО: имена полей (startTimestamp, endTimestamp) строго совпадают
 * в обеих моделях. Длительность и статус — через безопасный fallback.
 */
fun SessionEntity.toDomain(): Session = Session(
    id = SessionId.createOrNull(id) ?: SessionId.ZERO,
    projectId = ProjectId.createOrNull(projectId) ?: ProjectId.ZERO,
    startTimestamp = startTimestamp,
    endTimestamp = endTimestamp,
    durationSeconds = Duration.createOrNull(durationSeconds) ?: Duration.ZERO,
    rowCount = RowCount.createOrNull(rowCount) ?: RowCount.ZERO,
    updatedAt = updatedAt,
    syncStatus = SyncStatus.fromNameOrDefault(syncStatus),
    uuid = SessionUuid.createOrNull(uuid)
)

/**
 * Маппер [Session] (Domain слой) в [SessionEntity] (Data слой).
 *
 * @throws IllegalArgumentException если у сессии нет uuid.
 */
fun Session.toEntity(): SessionEntity = SessionEntity(
    id = id.value,
    projectId = projectId.value,
    startTimestamp = startTimestamp,
    endTimestamp = endTimestamp,
    durationSeconds = durationSeconds.seconds,
    rowCount = rowCount.value,
    updatedAt = updatedAt,
    syncStatus = syncStatus.name,
    uuid = requireNotNull(uuid) { "У сессии нет uuid" }.value
)
