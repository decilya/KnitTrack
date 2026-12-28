package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.domain.model.PatternSummary
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.knittrack.app.R
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.presentation.ComposeUiTestBase
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.shadows.ShadowToast

/** Compose-тесты [PatternEditorScreen]: пустое состояние, тулбар и показ ошибок. */
class PatternEditorScreenTest : ComposeUiTestBase() {

    private val viewModel = mockk<PatternEditorViewModel>(relaxed = true)
    private val strings = mutableMapOf<Int, String>()

    private val idle = PatternEditorContract.State(
        ui = PatternEditorContract.UiState(showEditTutorial = false)
    )

    private val pattern = Pattern(
        id = PatternId.create(1L),
        name = PatternName.create("Схема"),
        reading = PatternReading(Technique.KNITTING, PatternDirection.LTR, isReversible = false),
        content = PatternContent(rows = listOf(PatternRow(id = PatternRowId.create(10L), rowNumber = RowNumber.create(7))))
    )

    private fun showScreen(
        state: PatternEditorContract.State = idle,
        effects: Flow<PatternEditorContract.Effect> = emptyFlow()
    ) {
        every { viewModel.state } returns MutableStateFlow(state)
        every { viewModel.effect } returns effects
        composeRule.setContent {
            listOf(
                R.string.pattern_editor_create,
                R.string.action_delete,
                R.string.pattern_editor_load_error,
                R.string.error_retry,
                R.string.pattern_editor_create_title,
                R.string.pattern_editor_undo,
                R.string.pattern_editor_add_row,
                R.string.pattern_editor_add_error,
                R.string.pattern_editor_more,
                R.string.pattern_editor_tutorial_open,
                R.string.pattern_editor_legend_open,
                R.string.export_svg,
                R.string.export_pdf
            ).forEach { strings[it] = stringResource(it) }
            PatternEditorScreen(viewModel = viewModel, onNavigateBack = {})
        }
    }

    private fun text(id: Int) = strings.getValue(id)

    /** Без выбранной схемы кнопка «Создать» открывает диалог. */
    @Test
    fun createButtonOpensDialog() {
        showScreen()

        composeRule.onNodeWithText(text(R.string.pattern_editor_create)).performClick()

        composeRule.onNodeWithText(text(R.string.pattern_editor_create_title)).assertExists()
    }

    /** Без выбранной схемы видны все схемы; нажатие открывает нужную. */
    @Test
    fun catalogOpensPattern() {
        val rice = PatternSummary(PatternId.create(5L), PatternName.create("Рис"))
        showScreen(idle.copy(data = PatternEditorContract.DataState(availablePatterns = listOf(rice))))

        composeRule.onNodeWithText("Рис").performClick()

        verify(exactly = 1) { viewModel.onIntent(PatternEditorContract.Intent.SelectPattern(rice.id)) }
    }

    /** Схема удаляется из списка, но только после согласия. */
    @Test
    fun catalogDeletesAfterConfirmation() {
        val rice = PatternSummary(PatternId.create(5L), PatternName.create("Рис"))
        val delete = PatternEditorContract.Intent.DeletePattern(rice.id)
        showScreen(idle.copy(data = PatternEditorContract.DataState(availablePatterns = listOf(rice))))

        composeRule.onNodeWithContentDescription("Рис", substring = true).performClick()
        verify(exactly = 0) { viewModel.onIntent(delete) }
        composeRule.onNodeWithText(text(R.string.action_delete)).performClick()

        verify(exactly = 1) { viewModel.onIntent(delete) }
    }

    /** Новую схему можно завести из меню в заголовке, даже когда уже открыта другая. */
    @Test
    fun patternMenuOffersNewPattern() {
        showScreen(idle.copy(data = PatternEditorContract.DataState(pattern = pattern)))

        composeRule.onNodeWithText("Схема").performClick()
        composeRule.onNodeWithText(text(R.string.pattern_editor_create_title)).performClick()

        composeRule.onNode(isDialog()).assertExists()
    }

    /** Ошибка загрузки видна, и есть кнопка повтора. */
    @Test
    fun loadErrorOffersRetry() {
        val failed = idle.copy(data = PatternEditorContract.DataState(errorRes = R.string.pattern_editor_load_error))
        showScreen(failed)

        composeRule.onNodeWithText(text(R.string.pattern_editor_load_error)).assertExists()
        composeRule.onNodeWithText(text(R.string.error_retry)).performClick()

        verify(exactly = 1) { viewModel.onIntent(PatternEditorContract.Intent.Retry) }
    }

    /** Из схемы удалили все ряды: добавить новый можно прямо с пустого экрана. */
    @Test
    fun emptyPatternOffersToAddRow() {
        showScreen(idle.copy(data = PatternEditorContract.DataState(pattern = pattern.copy(content = PatternContent()))))

        composeRule.onNodeWithText(text(R.string.pattern_editor_add_row)).performClick()

        verify(exactly = 1) { viewModel.onIntent(PatternEditorContract.Intent.AddRow) }
    }

    /** Без операций отменять нечего: кнопка Undo выключена. */
    @Test
    fun undoIsDisabledWithoutOperations() {
        showScreen()

        composeRule.onNodeWithContentDescription(text(R.string.pattern_editor_undo)).assertIsNotEnabled()
    }

    /** Ошибка из ViewModel показывается пользователю. */
    @Test
    fun errorEffectShowsToast() {
        showScreen(effects = flowOf(PatternEditorContract.Effect.ShowError(R.string.pattern_editor_add_error)))
        composeRule.waitForIdle()

        assertEquals(text(R.string.pattern_editor_add_error), ShadowToast.getTextOfLatestToast())
    }

    /** Перечитывание после правки не убирает холст: иначе сбрасывались бы масштаб и положение. */
    @Test
    fun reloadKeepsPatternOnScreen() {
        val reloading = PatternEditorContract.DataState(
            pattern = pattern,
            isLoading = true
        )

        showScreen(idle.copy(data = reloading))

        composeRule.onNodeWithText("7", substring = true).assertExists()
    }

    /** Меню «Ещё»: экспорт, легенда и повтор туториала. */
    @Test
    fun overflowMenuListsSecondaryActions() {
        showScreen()

        composeRule.onNodeWithContentDescription(text(R.string.pattern_editor_more)).performClick()

        listOf(
            R.string.export_svg,
            R.string.export_pdf,
            R.string.pattern_editor_legend_open,
            R.string.pattern_editor_tutorial_open
        ).forEach { composeRule.onNodeWithText(text(it)).assertExists() }
    }

    /** Пункт легенды отправляет [PatternEditorContract.Intent.OpenLegendEditor]. */
    @Test
    fun legendMenuItemSendsIntent() {
        showScreen()

        composeRule.onNodeWithContentDescription(text(R.string.pattern_editor_more)).performClick()
        composeRule.onNodeWithText(text(R.string.pattern_editor_legend_open)).performClick()

        verify(exactly = 1) { viewModel.onIntent(PatternEditorContract.Intent.OpenLegendEditor) }
    }

    /** «Повторить туториал» отправляет [PatternEditorContract.Intent.ShowEditTutorial]. */
    @Test
    fun repeatTutorialMenuItemSendsIntent() {
        showScreen()

        composeRule.onNodeWithContentDescription(text(R.string.pattern_editor_more)).performClick()
        composeRule.onNodeWithText(text(R.string.pattern_editor_tutorial_open)).performClick()

        verify(exactly = 1) { viewModel.onIntent(PatternEditorContract.Intent.ShowEditTutorial) }
    }
}
