package com.knittrack.app.data.repository

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.preferences.SettingsKeys
import com.knittrack.app.domain.model.ClockReading
import com.knittrack.app.domain.model.TimerSnapshot
import com.knittrack.app.domain.service.TimerState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.UUID

/**
 * Снимок таймера на настоящем DataStore: что записано, то и поднимется после смерти процесса.
 *
 * **Ключевой момент:** DataStore создаётся в [TestScope.backgroundScope],
 * а не в `coroutineContext` теста. Если передать `coroutineContext`,
 * `runTest` считает DataStore-корутины «своими» и либо ждёт их вечно
 * (UncompletedCoroutinesError), либо закрывает файл до flush
 * (IOException в `SingleProcessDataStore.writeData`). `backgroundScope`
 * отменяется вместе с тестом, но `runTest` не ждёт его завершения —
 * DataStore успевает дописать файл до проверки.
 *
 * Robolectric нужен ради версии Android: без неё DataStore заменяет файл способом
 * для старых версий, который на Windows не работает.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class TimerSnapshotRepositoryImplTest {

    @get:Rule
    val tmpDir = TemporaryFolder()

    /**
     * Создаёт DataStore в [TestScope.backgroundScope] и репозиторий поверх
     * него, выполняет [block], после чего дожидается flush через
     * `dataStore.data.first()` (гарантия, что `edit` применён).
     *
     * Один вызов — один тест, один временный файл.
     */
    private suspend fun TestScope.withRepository(
        block: suspend (TimerSnapshotRepositoryImpl, DataStore<Preferences>) -> Unit
    ) {
        val file = File(tmpDir.root, "test_${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { file }
        )
        block(TimerSnapshotRepositoryImpl(dataStore), dataStore)
        // Ждём, пока DataStore применит все накопленные edit (flush).
        dataStore.data.first()
    }

    /** Собирает тестовый снимок с разумными умолчаниями. */
    private fun snapshot() = TimerSnapshot(
        state = TimerState.RUNNING,
        sessionStartTime = 1_000L,
        elapsedMillis = 700L,
        measuredAt = ClockReading(monotonic = 500L, wallClock = 1_700L, bootCount = 3)
    )

    /** Поднимается ровно тот снимок, который сохранили. */
    @Test
    fun savedSnapshotIsFound() = runTest {
        withRepository { repository, _ ->
            assertNull(repository.find())

            assertEquals(Result.Success(Unit), repository.save(snapshot()))

            assertEquals(snapshot(), repository.find())
        }
    }

    /** После сброса снимка нет. */
    @Test
    fun clearedSnapshotIsGone() = runTest {
        withRepository { repository, _ ->
            repository.save(snapshot())

            assertEquals(Result.Success(Unit), repository.clear())

            assertNull(repository.find())
        }
    }

    /** Неизвестное состояние в записи — снимка нет, а не сбой при запуске. */
    @Test
    fun corruptedSnapshotIsIgnored() = runTest {
        withRepository { repository, dataStore ->
            repository.save(snapshot())
            dataStore.edit { it[SettingsKeys.TIMER_STATE] = "BROKEN" }

            assertNull(repository.find())
        }
    }
}
