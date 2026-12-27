package com.knittrack.app.domain.repository

import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.model.TimerSnapshot

/** Хранилище идущей сессии таймера: по снимку он продолжает счёт после смерти процесса. */
interface TimerSnapshotRepository {

    /** Сохранённый снимок или `null`, если его нет либо запись неполна. */
    suspend fun find(): TimerSnapshot?

    /** Заменяет снимок на [snapshot] целиком. */
    suspend fun save(snapshot: TimerSnapshot): Result<Unit>

    /** Стирает снимок: таймер сброшен. */
    suspend fun clear(): Result<Unit>
}
