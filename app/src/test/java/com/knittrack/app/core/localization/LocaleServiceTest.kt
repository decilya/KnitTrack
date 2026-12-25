package com.knittrack.app.core.localization

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import android.content.Context
import android.content.res.Resources
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.knittrack.app.R
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Locale

/**
 * Юнит-тесты для [LocaleService].
 *
 * Покрывают:
 * - стартовое состояние флага isInitialized;
 * - загрузку supportedLanguages из ресурсов (включая mismatch);
 * - валидацию кода в setLanguage;
 * - логику ensureLanguageInitialized (первый запуск, повторный, ошибка I/O).
 *
 * DataStore<Preferences> заменён на [FakePreferencesDataStore] —
 * in-memory реализацию. mockk<DataStore<Preferences>> не подходит,
 * потому что edit — extension-функция, её нельзя замокать.
 *
 * Android API (Resources, Configuration) мокается через MockK — тесты
 * не требуют Robolectric. Приватный метод updateLocale подменяется
 * через spyk: context.resources.configuration в unit-тестах бросает
 * RuntimeException("Stub!"), поэтому реальный вызов невозможен.
 *
 * Locale.setDefault мутирует глобальное JVM-состояние — оригинал
 * сохраняется в setUp и восстанавливается в tearDown.
 */
class LocaleServiceTest {

    private lateinit var context: Context
    private lateinit var resources: Resources
    private lateinit var dataStore: FakePreferencesDataStore

    private val languageKey = stringPreferencesKey("app_language")

    private var originalLocale: Locale = Locale.getDefault()

    /** Запоминает локаль и готовит сервис. */
    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()

        context = mockk()
        resources = mockk()
        dataStore = FakePreferencesDataStore()

        every { context.resources } returns resources
        every { resources.getStringArray(R.array.supported_language_codes) } returns
            arrayOf("en", "ru")
        every { resources.getStringArray(R.array.supported_language_names) } returns
            arrayOf("English", "Русский")
    }

    /** Возвращает исходную локаль. */
    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    /**
     * Флаг isInitialized должен стартовать false — splash держится,
     * пока ensureLanguageInitialized не отработает.
     */
    @Test
    fun isInitializedStartsAsFalse() {
        val manager = LocaleService(context, dataStore)

        assertFalse(manager.isInitialized.value)
    }

    /**
     * FALLBACK_LANGUAGE — публичная константа. Проверяем значение,
     * чтобы случайное изменение не сломало fallback на английский.
     */
    @Test
    fun fALLBACKLANGUAGEIsEn() {
        assertEquals("en", LocaleService.FALLBACK_LANGUAGE)
    }

    /**
     * При рассогласовании размеров массивов codes и names
     * supportedLanguages должен вернуть пустой список,
     * а не упасть с IndexOutOfBounds.
     */
    @Test
    fun supportedLanguagesReturnsEmptyListWhenArraysMismatch() {
        every { resources.getStringArray(R.array.supported_language_codes) } returns
            arrayOf("en")
        every { resources.getStringArray(R.array.supported_language_names) } returns
            arrayOf("English", "Русский")

        val manager = LocaleService(context, dataStore)

        assertTrue(manager.supportedLanguages.isEmpty())
    }

    /**
     * Нормальный случай: codes и names zip-ятся в LanguageOption
     * с сохранением порядка. Expected строится через тот же zip,
     * поэтому тест не сломается при добавлении нового языка в arrays.xml.
     */
    @Test
    fun supportedLanguagesZipsCodesAndNamesCorrectly() {
        val codes = arrayOf("en", "ru")
        val names = arrayOf("English", "Русский")
        every { resources.getStringArray(R.array.supported_language_codes) } returns codes
        every { resources.getStringArray(R.array.supported_language_names) } returns names

        val manager = LocaleService(context, dataStore)

        val expected = codes.zip(names) { c, n -> LanguageOption(c, n) }.toList()
        assertEquals(expected, manager.supportedLanguages)
    }

    /**
     * setLanguage с неподдерживаемым кодом возвращает Result.Error
     * с AppError.ValidationError, не обращаясь к DataStore.
     */
    @Test
    fun setLanguage_returnsValidationErrorOnUnsupportedCode() = runTest {
        val manager = LocaleService(context, dataStore)

        val result = manager.setLanguage("ja")

        assertTrue("Ожидался Result.Error, получено: $result", result is Result.Error)
        val error = (result as Result.Error).error
        assertTrue(
            "Ожидался ValidationError, получено: $error",
            error is AppError.ValidationError
        )
    }

    /**
     * Пустой код тоже не поддерживается — возвращается Result.Error
     * с AppError.ValidationError.
     */
    @Test
    fun setLanguage_returnsValidationErrorOnEmptyCode() = runTest {
        val manager = LocaleService(context, dataStore)

        val result = manager.setLanguage("")

        assertTrue("Ожидался Result.Error, получено: $result", result is Result.Error)
        val error = (result as Result.Error).error
        assertTrue(
            "Ожидался ValidationError, получено: $error",
            error is AppError.ValidationError
        )
    }

    /**
     * ensureLanguageInitialized в любом случае (успех или ошибка)
     * выставляет isInitialized = true через finally — splash скроется.
     */
    @Test
    fun ensureLanguageInitializedSetsIsInitializedToTrueOnSuccess() = runTest {
        val manager = spyk(LocaleService(context, dataStore))
        every { manager.updateLocale(any()) } returns Unit

        manager.ensureLanguageInitialized()

        assertTrue(manager.isInitialized.value)
    }

    /**
     * Даже если updateLocale упал — isInitialized должен стать true
     * через finally. Лучше показать UI на системном языке, чем
     * застрять на splash-экране навсегда.
     */
    @Test
    fun ensureLanguageInitializedSetsIsInitializedToTrueEvenOnError() = runTest {
        val manager = spyk(LocaleService(context, dataStore))
        every { manager.updateLocale(any()) } throws RuntimeException("test error")

        try {
            manager.ensureLanguageInitialized()
        } catch (_: RuntimeException) {
            // ожидаемо — падение из updateLocale
        }

        assertTrue(manager.isInitialized.value)
    }

    /**
     * Первый запуск: в DataStore нет сохранённого языка → берётся
     * defaultLanguage и сохраняется через edit для консистентности.
     * Проверяем состояние DataStore после вызова.
     */
    @Test
    fun ensureLanguageInitializedSavesDefaultLanguageWhenNoneStored() = runTest {
        val manager = spyk(LocaleService(context, dataStore))
        every { manager.updateLocale(any()) } returns Unit

        manager.ensureLanguageInitialized()

        val saved = dataStore.data.first()[languageKey]
        assertTrue("Язык должен быть сохранён после первого запуска", saved != null)
    }

    /**
     * Повторный запуск: язык уже сохранён → edit не должен вызываться,
     * иначе мы бы перезаписывали выбор пользователя при каждом старте.
     * Проверяем, что сохранённое значение не изменилось.
     */
    @Test
    fun ensureLanguageInitializedDoesNotOverwriteExistingLanguage() = runTest {
        // Предварительно сохраняем язык — имитация второго запуска.
        dataStore.edit { it[languageKey] = "en" }

        val manager = spyk(LocaleService(context, dataStore))
        every { manager.updateLocale(any()) } returns Unit

        manager.ensureLanguageInitialized()

        val saved = dataStore.data.first()[languageKey]
        assertEquals("en", saved)
    }

    /**
     * In-memory реализация DataStore<Preferences> для тестов.
     *
     * Заменяет mockk, потому что edit — extension-функция на DataStore,
     * её нельзя замокать через MockK. Эта реализация ведёт себя как
     * настоящий DataStore: updateData + edit работают по контракту API.
     */
    private class FakePreferencesDataStore : DataStore<Preferences> {
        private val state = MutableStateFlow<Preferences>(emptyPreferences())

        override val data: Flow<Preferences> = state

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences
        ): Preferences {
            val newValue = transform(state.value)
            state.value = newValue
            return newValue
        }
    }
}
