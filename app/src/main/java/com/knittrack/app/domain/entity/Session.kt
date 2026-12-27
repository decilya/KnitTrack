package com.knittrack.app.domain.entity

import androidx.annotation.Keep
import com.knittrack.app.core.common.SyncStatus

/**
 * Доменная модель сессии вязания.
 *
 * VO-миграция: `id: SessionId`, `projectId: ProjectId`,
 * `rowCount: RowCount`. На границе с Room/DTO разворачиваются в примитивы
 * (в [SessionRepositoryImpl] и мапперах).
 *
 * @property id Уникальный идентификатор сессии.
 * @property projectId Идентификатор проекта-владельца.
 * @property startTimestamp Время начала сессии (в миллисекундах).
 * @property endTimestamp Время окончания сессии (в миллисекундах).
 * @property durationSeconds Длительность сессии (VO [Duration]).
 * @property rowCount Количество связанных рядов за сессию.
 * @property updatedAt Временная метка последнего обновления сессии.
 * @property syncStatus Статус синхронизации (по умолчанию PENDING).
 * @property uuid Устойчивый ключ; null — сессия ещё не сохранена или пришла из бэкапа до 1.4.
 */
@Keep
data class Session(
    val id: SessionId = SessionId.ZERO,
    val projectId: ProjectId,
    val startTimestamp: Long,
    val endTimestamp: Long,
    val durationSeconds: Duration,
    val rowCount: RowCount,
    val updatedAt: Long,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val uuid: SessionUuid? = null
) {
    /** Нет ни времени, ни рядов: хранить нечего. */
    val isEmpty: Boolean get() = durationSeconds == Duration.ZERO && rowCount == RowCount.ZERO

    /** Та же сессия с исправленными временем и рядами; начало не меняется. */
    fun corrected(duration: Duration, rows: RowCount): Session = copy(
        endTimestamp = duration.endAfter(startTimestamp),
        durationSeconds = duration,
        rowCount = rows
    )
}
