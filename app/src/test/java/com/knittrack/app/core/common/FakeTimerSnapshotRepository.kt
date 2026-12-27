package com.knittrack.app.core.common

import com.knittrack.app.domain.model.TimerSnapshot
import com.knittrack.app.domain.repository.TimerSnapshotRepository

/** [TimerSnapshotRepository] в памяти: тест видит [snapshot] и может подложить свой. */
class FakeTimerSnapshotRepository : TimerSnapshotRepository {

    /** Сохранённый снимок. */
    var snapshot: TimerSnapshot? = null

    /** Если задан, [save] возвращает эту ошибку и снимок не меняет. */
    var saveFailure: AppError? = null

    override suspend fun find(): TimerSnapshot? = snapshot

    override suspend fun save(snapshot: TimerSnapshot): Result<Unit> {
        saveFailure?.let { return Result.Error(it) }
        this.snapshot = snapshot
        return Result.Success(Unit)
    }

    override suspend fun clear(): Result<Unit> {
        snapshot = null
        return Result.Success(Unit)
    }
}
