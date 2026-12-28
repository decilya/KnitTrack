package com.knittrack.app.platform.crash

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.flow
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.knittrack.app.data.repository.SettingsRepositoryImpl
import io.mockk.Ordering
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

/** Отчёты об ошибках уходят только с разрешения. Настройки настоящие, Firebase подменён. */
@OptIn(ExperimentalCoroutinesApi::class)
class CrashReportsTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val crashlytics = mockk<FirebaseCrashlytics>(relaxed = true)

    /** Подменяет Firebase. */
    @Before
    fun replaceFirebase() {
        mockkStatic(FirebaseCrashlytics::class)
        every { FirebaseCrashlytics.getInstance() } returns crashlytics
    }

    /** Возвращает настоящий Firebase остальным тестам. */
    @After
    fun restoreFirebase() = unmockkStatic(FirebaseCrashlytics::class)

    private fun TestScope.settings() = SettingsRepositoryImpl(
        PreferenceDataStoreFactory.create(scope = backgroundScope) { File(folder.root, "crash.preferences_pb") }
    )

    /** Запрет действует сразу и удаляет накопленное, чтобы оно не ушло, когда отчёты снова разрешат. */
    @Test
    fun refusalStopsReportsAndDropsStoredOnes() = runTest(UnconfinedTestDispatcher()) {
        val settings = settings()
        backgroundScope.launch { CrashReports(settings).follow() }

        settings.setCrashReportsEnabled(false)
        settings.setCrashReportsEnabled(true)

        verify(ordering = Ordering.SEQUENCE) {
            crashlytics.setCrashlyticsCollectionEnabled(false)
            crashlytics.deleteUnsentReports()
            crashlytics.setCrashlyticsCollectionEnabled(true)
        }
    }

    /** Выбор не прочитался: Firebase остаётся при последнем известном, отказ не превращается в согласие. */
    @Test
    fun lostChoiceDoesNotTurnReportsOn() = runTest(UnconfinedTestDispatcher()) {
        val unreadable = object : DataStore<Preferences> {
            override val data = flow<Preferences> { throw IOException("файл не читается") }
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences) = error("не нужна")
        }

        listOf(settings(), SettingsRepositoryImpl(unreadable)).forEach { lost ->
            backgroundScope.launch { CrashReports(lost).follow() }
        }

        verify(exactly = 0) { crashlytics.setCrashlyticsCollectionEnabled(any<Boolean>()) }
    }

    /** Без разрешения ошибка не попадает даже в отчёт, который ждёт на телефоне. */
    @Test
    fun errorIsNotRecordedWithoutPermission() {
        val refused = IOException("refused")
        val allowed = IOException("allowed")
        every { crashlytics.isCrashlyticsCollectionEnabled } returnsMany listOf(false, true)

        CrashlyticsTree().e(refused)
        CrashlyticsTree().e(allowed)

        verify(exactly = 0) { crashlytics.recordException(refused) }
        verify(exactly = 1) { crashlytics.recordException(allowed) }
    }
}
