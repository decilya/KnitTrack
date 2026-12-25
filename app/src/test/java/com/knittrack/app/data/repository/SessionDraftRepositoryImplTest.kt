package com.knittrack.app.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import com.knittrack.app.core.preferences.SettingsKeys
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.model.SessionDraft
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Хранение незавершённой сессии в DataStore. */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionDraftRepositoryImplTest {

    /** Каталог для файла настроек. */
    @get:Rule
    val folder = TemporaryFolder()

    private val draft = SessionDraft(ProjectId.create(3L), RowCount.create(12))

    private fun TestScope.dataStore() = PreferenceDataStoreFactory.create(scope = backgroundScope) {
        File(folder.root, "draft.preferences_pb")
    }

    /** Сохранённая сессия читается с тем же проектом и рядами. */
    @Test
    fun savedDraftIsFound() = runTest {
        val repository = SessionDraftRepositoryImpl(dataStore())

        repository.save(draft)

        assertEquals(draft, repository.find())
    }

    /** После очистки незавершённой сессии нет. */
    @Test
    fun clearedDraftIsAbsent() = runTest {
        val repository = SessionDraftRepositoryImpl(dataStore())
        repository.save(draft)

        repository.clear()

        assertNull(repository.find())
    }

    /** Повреждённый идентификатор проекта не превращается в чужой проект. */
    @Test
    fun corruptedProjectIdIsIgnored() = runTest {
        val store = dataStore()
        store.edit {
            it[SettingsKeys.SESSION_PROJECT_ID] = -1L
            it[SettingsKeys.SESSION_ROW_COUNT] = 5
        }

        assertNull(SessionDraftRepositoryImpl(store).find())
    }
}
