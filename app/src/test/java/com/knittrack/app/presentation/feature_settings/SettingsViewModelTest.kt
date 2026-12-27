package com.knittrack.app.presentation.feature_settings

import com.knittrack.app.R
import com.knittrack.app.core.base.CoroutineTestRule
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.localization.LanguageOption
import com.knittrack.app.core.localization.LocaleService
import com.knittrack.app.domain.entity.ThemeMode
import com.knittrack.app.domain.repository.DataExporter
import com.knittrack.app.domain.repository.DataImporter
import com.knittrack.app.domain.repository.SettingsRepository
import com.knittrack.app.presentation.feature_settings.SettingsContract.Action
import com.knittrack.app.presentation.feature_settings.SettingsContract.Effect
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Настройки, выбор языка, экспорт и импорт на экране настроек. */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    /** Главный диспетчер без очереди: init отрабатывает до первой проверки. */
    @get:Rule
    val coroutineRule = CoroutineTestRule(UnconfinedTestDispatcher())

    private val languages = listOf(LanguageOption("ru", "Русский"), LanguageOption("en", "English"))
    private val failure = Result.Error(AppError.UnknownError(IllegalStateException("сбой")))
    private val output = OutputStream.nullOutputStream()
    private val input = InputStream.nullInputStream()

    private val settings = mockk<SettingsRepository> {
        every { themeModeFlow } returns flowOf(ThemeMode.DARK)
        every { hapticsEnabledFlow } returns flowOf(false)
        every { keepScreenOnFlow } returns flowOf(false)
        every { legendAddButtonVisibleFlow } returns flowOf(false)
    }
    private val locale = mockk<LocaleService> {
        every { supportedLanguages } returns languages
        every { getCurrentLanguageFlow() } returns flowOf("en")
    }
    private val exporter = mockk<DataExporter>()
    private val importer = mockk<DataImporter>()

    private fun viewModel() = SettingsViewModel(settings, locale, exporter, importer)

    private fun message(res: Int) = Effect.ShowMessage(res)

    /** Экран показывает сохранённые настройки, а не значения по умолчанию. */
    @Test
    fun savedSettingsAreShown() = runTest {
        val expected = SettingsContract.State(
            themeMode = ThemeMode.DARK, hapticsEnabled = false, keepScreenOn = false, legendAddButtonVisible = false,
            currentLanguage = "en", supportedLanguages = languages, isLoading = false
        )

        assertEquals(expected, viewModel().state.value)
    }

    /** Каждый переключатель сохраняет свою настройку. */
    @Test
    fun changedSettingIsSaved() = runTest {
        coEvery { settings.setThemeMode(any()) } returns Result.Success(Unit)
        coEvery { settings.setHapticsEnabled(any()) } returns Result.Success(Unit)
        coEvery { settings.setKeepScreenOn(any()) } returns Result.Success(Unit)
        coEvery { settings.setLegendAddButtonVisible(any()) } returns Result.Success(Unit)
        val viewModel = viewModel()

        listOf(
            Action.ChangeThemeMode(ThemeMode.LIGHT), Action.ToggleHaptics(true),
            Action.ToggleKeepScreenOn(true), Action.ToggleLegendAddButton(true)
        ).forEach(viewModel::onAction)

        coVerify(exactly = 1) {
            settings.setThemeMode(ThemeMode.LIGHT)
            settings.setHapticsEnabled(true)
            settings.setKeepScreenOn(true)
            settings.setLegendAddButtonVisible(true)
        }
    }

    /** О несохранённой настройке пользователь узнаёт. */
    @Test
    fun settingFailureIsReported() = runTest {
        coEvery { settings.setHapticsEnabled(any()) } returns failure
        val viewModel = viewModel()

        viewModel.onAction(Action.ToggleHaptics(true))

        assertEquals(message(R.string.settings_error_generic), viewModel.effect.first())
    }

    /** Экран пересоздаётся, только если язык действительно сменился. */
    @Test
    fun languageChangeRecreatesScreen() = runTest {
        coEvery { locale.setLanguage("ru") } returns Result.Success(Unit)
        coEvery { locale.setLanguage("xx") } returns failure
        val viewModel = viewModel()

        viewModel.onAction(Action.ChangeLanguage("xx"))
        viewModel.onAction(Action.ChangeLanguage("ru"))

        assertEquals(
            listOf(message(R.string.settings_error_generic), Effect.RecreateActivity),
            viewModel.effect.take(2).toList()
        )
    }

    /** Об исходе экспорта сообщается, и его можно запустить снова. */
    @Test
    fun exportOutcomeIsReported() = runTest {
        coEvery { exporter.exportTo(output) } returnsMany listOf(failure, Result.Success(Unit))
        val viewModel = viewModel()

        repeat(2) { viewModel.onAction(Action.RequestExport(output)) }

        assertEquals(
            listOf(message(R.string.settings_export_error), message(R.string.settings_export_success)),
            viewModel.effect.take(2).toList()
        )
        assertEquals(false, viewModel.state.value.isExporting)
    }

    /** Причина отказа, которую пользователь может исправить, называется прямо. */
    @Test
    fun importOutcomeIsReported() = runTest {
        mapOf(
            Result.Success(Unit) to R.string.settings_import_success,
            failure to R.string.settings_import_error,
            Result.Error(AppError.ValidationError(ErrorCode.IMPORT_ROW_CONFLICT)) to R.string.error_import_row_conflict,
            Result.Error(AppError.ValidationError(ErrorCode.INVALID_BACKUP_OPERATIONS)) to R.string.error_invalid_backup
        ).forEach { (outcome, expected) ->
            coEvery { importer.importFrom(input) } returns outcome
            val viewModel = viewModel()

            viewModel.onAction(Action.ImportData(input))

            assertEquals("$outcome", message(expected), viewModel.effect.first())
            assertEquals("$outcome", false, viewModel.state.value.isImporting)
        }
    }

    /** Повторное нажатие не запускает второй экспорт, а импорт от экспорта не зависит. */
    @Test
    fun runningExportBlocksOnlyExport() = runTest {
        val gate = CompletableDeferred<Unit>()
        coEvery { exporter.exportTo(output) } coAnswers {
            gate.await()
            Result.Success(Unit)
        }
        coEvery { importer.importFrom(input) } returns Result.Success(Unit)
        val viewModel = viewModel()

        repeat(2) { viewModel.onAction(Action.RequestExport(output)) }
        viewModel.onAction(Action.ImportData(input))
        assertEquals(true, viewModel.state.value.isExporting)
        gate.complete(Unit)

        assertEquals(
            listOf(message(R.string.settings_import_success), message(R.string.settings_export_success)),
            viewModel.effect.take(2).toList()
        )
        coVerify(exactly = 1) { exporter.exportTo(output) }
    }

    /** Бэкап сменил язык — после сообщения об успехе экран пересоздаётся. */
    @Test
    fun importThatChangesLanguageRecreatesScreen() = runTest {
        every { locale.getCurrentLanguageFlow() } returnsMany listOf(flowOf("ru"), flowOf("en"))
        coEvery { importer.importFrom(input) } returns Result.Success(Unit)
        val viewModel = viewModel()

        viewModel.onAction(Action.ImportData(input))

        assertEquals(
            listOf(message(R.string.settings_import_success), Effect.RecreateActivity),
            viewModel.effect.take(2).toList()
        )
    }
}
