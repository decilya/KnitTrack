package com.knittrack.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.preferences.SettingsKeys
import com.knittrack.app.core.preferences.editSafely
import com.knittrack.app.core.preferences.safeData
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.model.SessionDraft
import com.knittrack.app.domain.repository.SessionDraftRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Реализация [SessionDraftRepository] на DataStore Preferences.
 *
 * @param dataStore Единый DataStore приложения.
 */
class SessionDraftRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : SessionDraftRepository {

    override suspend fun find(): SessionDraft? {
        val preferences = dataStore.safeData.first()
        val projectId = preferences[SettingsKeys.SESSION_PROJECT_ID]?.let(ProjectId::createOrNull)
        val rowCount = preferences[SettingsKeys.SESSION_ROW_COUNT]?.let(RowCount::createOrNull)
        return if (projectId != null && rowCount != null) SessionDraft(projectId, rowCount) else null
    }

    override suspend fun save(draft: SessionDraft): Result<Unit> = dataStore.editSafely("saveSessionDraft") {
        it[SettingsKeys.SESSION_PROJECT_ID] = draft.projectId.value
        it[SettingsKeys.SESSION_ROW_COUNT] = draft.rowCount.value
    }

    override suspend fun clear(): Result<Unit> = dataStore.editSafely("clearSessionDraft") {
        it.remove(SettingsKeys.SESSION_PROJECT_ID)
        it.remove(SettingsKeys.SESSION_ROW_COUNT)
    }
}
