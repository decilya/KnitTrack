package com.knittrack.app.domain.repository

import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.model.SessionDraft

/** Хранилище незавершённой сессии; переживает уход с экрана и смерть процесса. */
interface SessionDraftRepository {

    /** Незавершённая сессия или `null`, если её нет. */
    suspend fun find(): SessionDraft?

    /** Заменяет незавершённую сессию на [draft]. */
    suspend fun save(draft: SessionDraft): Result<Unit>

    /** Забывает незавершённую сессию: она сохранена или сброшена. */
    suspend fun clear(): Result<Unit>
}
