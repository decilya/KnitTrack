package com.knittrack.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.gson.Gson
import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.localization.LocaleService
import com.knittrack.app.data.local.AppDatabase
import com.knittrack.app.data.local.DatabaseCallback
import com.knittrack.app.data.parser.GsonBackupParser
import com.knittrack.app.domain.entity.ThemeMode
import com.knittrack.app.core.common.FakeTimeProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Locale

/** Пользовательские настройки в бэкапе: что переносится и что остаётся на устройстве. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class BackupPreferencesRoundTripTest {

    /** Временные файлы DataStore. */
    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val dispatcher = UnconfinedTestDispatcher()
    private val initialLocale = Locale.getDefault()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .allowMainThreadQueries()
        .addCallback(DatabaseCallback)
        .build()

    /** Возвращает локаль JVM и закрывает базу. */
    @After
    fun tearDown() {
        Locale.setDefault(initialLocale)
        db.close()
    }

    /** Тема, вибрация, экран, легенда и язык переезжают; состояние устройства — нет. */
    @Test
    fun userPreferencesAreRestored_deviceStateIsNot() = runTest(dispatcher) {
        val source = Device("source", this)
        val dest = Device("dest", this)
        source.settings.setThemeMode(ThemeMode.DARK)
        source.settings.setHapticsEnabled(false)
        source.settings.setKeepScreenOn(false)
        source.settings.setLegendAddButtonVisible(false)
        source.locale.setLanguage("ru")
        source.settings.setEditTutorialShown(true)

        val backup = source.export()
        assertTrue(dest.import(backup) is Result.Success)

        assertEquals(ThemeMode.DARK, dest.settings.themeModeFlow.first())
        assertFalse(dest.settings.hapticsEnabledFlow.first())
        assertFalse(dest.settings.keepScreenOnFlow.first())
        assertFalse(dest.settings.legendAddButtonVisibleFlow.first())
        assertEquals("ru", dest.locale.getCurrentLanguageFlow().first())
        assertFalse(dest.settings.editTutorialShownFlow.first())
        assertFalse(backup.decodeToString().contains("utorial"))
        assertFalse(backup.decodeToString().contains("otifications"))
    }

    /** Переключатель уведомлений из старых бэкапов пропускается, остальные настройки применяются. */
    @Test
    fun removedNotificationsSettingIsIgnored() = runTest(dispatcher) {
        val dest = Device("dest", this)
        val oldBackup = """{"version":"1.4","settings":{"notificationsEnabled":false,"themeMode":"DARK"}}"""

        assertTrue(dest.import(oldBackup.toByteArray()) is Result.Success)

        assertEquals(ThemeMode.DARK, dest.settings.themeModeFlow.first())
        assertTrue(dest.settings.hapticsEnabledFlow.first())
    }

    /** Бэкап без секции настроек не трогает настройки устройства. */
    @Test
    fun backupWithoutSettingsKeepsDevicePreferences() = runTest(dispatcher) {
        val dest = Device("dest", this)
        dest.settings.setThemeMode(ThemeMode.LIGHT)

        assertTrue(dest.import("""{"version":"1.3"}""".toByteArray()) is Result.Success)

        assertEquals(ThemeMode.LIGHT, dest.settings.themeModeFlow.first())
    }

    /** Устройство: свои DataStore-настройки и общие для теста экспорт и импорт. */
    private inner class Device(name: String, scope: TestScope) {
        private val store = PreferenceDataStoreFactory.create(scope = scope.backgroundScope) {
            folder.newFile("$name.preferences_pb").also { it.delete() }
        }
        val settings = SettingsRepositoryImpl(store)
        val locale = LocaleService(context, store)
        private val preferences = BackupPreferences(settings, locale)

        suspend fun export(): ByteArray {
            val bytes = ByteArrayOutputStream()
            val exporter = DataExporterImpl(
                BackupRepositoryImpl(db, db.projectDao(), db.sessionDao(), UuidGenerator(), FakeTimeProvider()),
                GsonBackupParser(Gson()), FakeTimeProvider(wallClock = 1L), preferences, dispatcher
            )
            assertTrue(exporter.exportTo(bytes) is Result.Success)
            return bytes.toByteArray()
        }

        suspend fun import(backup: ByteArray): Result<Unit> = DataImporterImpl(
            BackupRepositoryImpl(db, db.projectDao(), db.sessionDao(), UuidGenerator(), FakeTimeProvider()),
            GsonBackupParser(Gson()), preferences, dispatcher
        ).importFrom(ByteArrayInputStream(backup))
    }
}
