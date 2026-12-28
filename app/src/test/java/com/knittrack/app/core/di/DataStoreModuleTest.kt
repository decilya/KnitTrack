package com.knittrack.app.core.di

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import com.knittrack.app.core.preferences.SettingsKeys
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Хранилище настроек в том виде, в каком его получает приложение. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DataStoreModuleTest {

    /** Испорченный файл заменяется пустым: иначе настройки и таймер не записались бы до переустановки. */
    @Test
    fun corruptedFileDoesNotBlockWriting() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.preferencesDataStoreFile("settings").apply {
            checkNotNull(parentFile).mkdirs()
            writeBytes(ByteArray(size = 16) { -1 })
        }
        val store = DataStoreModule.provideDataStore(context)

        store.edit { it[SettingsKeys.THEME_MODE] = "DARK" }

        assertEquals("DARK", store.data.first()[SettingsKeys.THEME_MODE])
    }
}
