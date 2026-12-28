package com.knittrack.app.core.localization

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.knittrack.app.R
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale

/** Язык приложения на русском телефоне: ресурсы и DataStore настоящие. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "ru")
class LocaleServiceTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val phoneLocale = Locale.getDefault()

    /** Возвращает локаль: она общая для всех тестов в JVM. */
    @After
    fun restoreLocale() = Locale.setDefault(phoneLocale)

    private fun TestScope.store() = PreferenceDataStoreFactory.create(scope = backgroundScope) {
        File(folder.root, "language.preferences_pb")
    }

    private fun title() = context.getString(R.string.settings_title)

    /** Язык телефона не важен: приложение начинает с английского и держится выбранного. */
    @Test
    fun startsInEnglishAndKeepsChosenLanguage() = runTest {
        val store = store()
        val service = LocaleService(context, store)
        assertNull("до чтения настроек язык неизвестен", service.language.value)

        service.ensureLanguageInitialized()
        assertEquals("en" to "Settings", service.language.value to title())

        assertEquals(Result.Success(Unit), service.setLanguage("ru"))
        assertEquals("ru" to "Настройки", service.language.value to title())

        val restarted = LocaleService(context, store).apply { ensureLanguageInitialized() }
        assertEquals("ru", restarted.language.value)
    }

    /** У экрана свои ресурсы: они остаются на языке телефона, пока их не перевели. */
    @Test
    fun screenResourcesAreTranslatedSeparately() = runTest {
        val screen = context.createConfigurationContext(Configuration().apply { setLocale(Locale.forLanguageTag("ru")) })
        val service = LocaleService(context, store()).apply { ensureLanguageInitialized() }
        assertEquals("Настройки", screen.getString(R.string.settings_title))

        service.localize(screen)

        assertEquals("Settings", screen.getString(R.string.settings_title))
    }

    /** Язык, которого в приложении нет, не включается. */
    @Test
    fun unknownLanguageIsRejected() = runTest {
        val service = LocaleService(context, store()).apply { ensureLanguageInitialized() }

        val outcome = service.setLanguage("ja")

        assertEquals(ErrorCode.UNSUPPORTED_LANGUAGE, (outcome as Result.Error).error.code)
        assertEquals("en", service.language.value)
    }

    /** Если коды и названия языков в arrays.xml разошлись, выбора нет, но приложение работает. */
    @Test
    fun mismatchedLanguageArraysGiveNoChoice() = runTest {
        val broken = mockk<Context> {
            every { resources.getStringArray(R.array.supported_language_codes) } returns arrayOf("en")
            every { resources.getStringArray(R.array.supported_language_names) } returns arrayOf("English", "Русский")
        }

        assertTrue(LocaleService(broken, store()).supportedLanguages.isEmpty())
    }
}
