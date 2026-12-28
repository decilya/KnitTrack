package com.knittrack.app.core.localization

import android.content.Context
import android.content.res.Configuration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.knittrack.app.R
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.preferences.editSafely
import com.knittrack.app.core.preferences.safeData
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import timber.log.Timber
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Модель поддерживаемого языка.
 *
 * @property code ISO 639-1 код языка (например, "ru", "en").
 * @property displayName Название языка на самом языке ("Русский", "English").
 */
data class LanguageOption(val code: String, val displayName: String)

/**
 * Язык приложения: один на весь интерфейс и не зависит от языка телефона.
 *
 * - Список языков читается из res/values/arrays.xml, новый добавляется без правок Kotlin.
 * - Пока язык не выбран, приложение на английском.
 * - Ресурсы переводит [localize]: у приложения и у каждого экрана они свои.
 *
 * DataStore один на приложение и приходит из DataStoreModule: второй на тот же файл роняет приложение.
 *
 * @param context Контекст приложения.
 * @param dataStore Общий DataStore, предоставляемый DataStoreModule.
 */
@Singleton
class LocaleService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dataStore: DataStore<Preferences>
) {
    private val languageKey = stringPreferencesKey("app_language")

    private val _language = MutableStateFlow<String?>(null)

    /** Действующий язык; null — настройки ещё не прочитаны и показывать экран рано. */
    val language: StateFlow<String?> = _language.asStateFlow()

    /**
     * Список поддерживаемых языков, читается из ресурсов.
     * Кэшируется через lazy — ресурсы не меняются в рантайме.
     *
     * ВАЖНО: включает защиту от рассогласования размеров массивов codes и names,
     * что критично при ручном добавлении новых языков в arrays.xml.
     */
    val supportedLanguages: List<LanguageOption> by lazy {
        val codes = context.resources.getStringArray(R.array.supported_language_codes)
        val names = context.resources.getStringArray(R.array.supported_language_names)

        if (codes.size != names.size) {
            Timber.e(
                "Language arrays mismatch: codes=%d, names=%d. " +
                "Check res/values/arrays.xml — количество элементов должно совпадать!",
                codes.size, names.size
            )
            emptyList()
        } else {
            codes.zip(names) { code, name -> LanguageOption(code, name) }
        }
    }

    /** Включает сохранённый язык. Вызывается один раз при запуске, до первого экрана. */
    suspend fun ensureLanguageInitialized() = use(getCurrentLanguageFlow().first())

    /** Выбранный язык, а пока его не выбирали — [DEFAULT_LANGUAGE]. */
    fun getCurrentLanguageFlow(): Flow<String> = dataStore.safeData.map { prefs ->
        prefs[languageKey]?.takeIf { stored -> supportedLanguages.any { it.code == stored } } ?: DEFAULT_LANGUAGE
    }

    /**
     * Устанавливает язык пользователя.
     *
     * @param langCode ISO 639-1 код языка.
     * @return [Result.Success] или [Result.Error] с [AppError.ValidationError]
     *   при неподдерживаемом коде, либо [AppError.IoError] при сбое DataStore.
     */
    suspend fun setLanguage(langCode: String): Result<Unit> {
        if (supportedLanguages.none { it.code == langCode }) {
            return Result.Error(
                AppError.ValidationError(
                    ErrorCode.UNSUPPORTED_LANGUAGE,
                    "Unsupported: $langCode. Supported: ${supportedLanguages.map { it.code }}"
                )
            )
        }
        return dataStore.editSafely("setLanguage") { it[languageKey] = langCode }
            .onSuccess { use(langCode) }
    }

    private fun use(langCode: String) {
        translate(context, langCode)
        _language.value = langCode
    }

    /**
     * Переводит ресурсы [target] на действующий язык. Нужно каждому новому экрану, а приложению —
     * после смены настроек телефона: система возвращает ресурсы к своему языку.
     */
    fun localize(target: Context) {
        language.value?.let { translate(target, it) }
    }

    /** Контекст на языке [langCode]; действующий язык не меняется. */
    fun contextIn(langCode: String): Context = context.createConfigurationContext(configurationOf(context, langCode))

    private fun translate(target: Context, langCode: String) {
        Locale.setDefault(Locale.forLanguageTag(langCode))
        @Suppress("DEPRECATION") // Замена работает только с Android 13.
        target.resources.updateConfiguration(configurationOf(target, langCode), target.resources.displayMetrics)
    }

    private fun configurationOf(target: Context, langCode: String): Configuration =
        Configuration(target.resources.configuration).apply { setLocale(Locale.forLanguageTag(langCode)) }

    /** Язык до первого выбора. */
    companion object {
        /** Английский — решение владельца; переключатель есть на первом экране. */
        const val DEFAULT_LANGUAGE = "en"
    }
}
