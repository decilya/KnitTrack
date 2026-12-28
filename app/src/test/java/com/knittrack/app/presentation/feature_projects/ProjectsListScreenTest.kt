package com.knittrack.app.presentation.feature_projects

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.knittrack.app.R
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.model.PatternSummary
import com.knittrack.app.presentation.ComposeUiTestBase
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Test

/** Compose-тесты [ProjectsListScreen]: переходы с карточки, пустое состояние и повтор загрузки. */
class ProjectsListScreenTest : ComposeUiTestBase() {

    private val viewModel = mockk<ProjectsListViewModel>(relaxed = true)
    private val languageViewModel = mockk<LanguageViewModel>(relaxed = true) {
        every { current } returns MutableStateFlow(null)
    }
    private val events = mutableListOf<ProjectsDestination>()
    private val strings = mutableMapOf<Int, String>()

    private val project = ProjectsContract.ProjectUiModel(
        id = 7L,
        name = ProjectName.create("Свитер"),
        categoryRes = R.string.category_knitting,
        patternId = 3L
    )

    private fun showScreen(state: ProjectsContract.State) {
        every { viewModel.state } returns MutableStateFlow(state)
        composeRule.setContent {
            listOf(R.string.action_stats, R.string.pattern_editor_open, R.string.error_retry, R.string.add_project,
                R.string.project_menu, R.string.pattern_choose, R.string.pattern_none,
                R.string.project_edit, R.string.project_delete, R.string.action_delete)
                .forEach { strings[it] = stringResource(it) }
            ProjectsListScreen({ events += it }, viewModel, languageViewModel)
        }
    }

    private fun loaded(vararg projects: ProjectsContract.ProjectUiModel) =
        ProjectsContract.State(projects = projects.toList(), isLoading = false)

    private fun text(id: Int) = strings.getValue(id)

    /** Иконка статистики на карточке открывает статистику, а не таймер. */
    @Test
    fun statsIconOpensStatsOnly() {
        showScreen(loaded(project))

        composeRule.onNodeWithContentDescription(text(R.string.action_stats)).performClick()

        assertEquals(listOf(ProjectsDestination.Stats(7L)), events)
    }

    /** Тап по карточке открывает таймер проекта. */
    @Test
    fun cardClickOpensTimer() {
        showScreen(loaded(project))

        composeRule.onNodeWithText("Свитер").performClick()

        assertEquals(listOf(ProjectsDestination.Counter(7L)), events)
    }

    /** Долгий тап открывает то же меню, что и кнопка: в нём есть редактор схемы. */
    @Test
    fun longClickOpensPatternEditorMenu() {
        showScreen(loaded(project))

        composeRule.onNodeWithText("Свитер").performTouchInput { longClick() }
        composeRule.onNodeWithText(text(R.string.pattern_editor_open)).performClick()

        assertEquals(listOf(ProjectsDestination.PatternEditor(3L)), events)
    }

    /** Без схемы меню предлагает выбрать её, но не открыть; выбор уходит в ViewModel. */
    @Test
    fun menuAttachesPattern() {
        val rice = PatternSummary(PatternId.create(4L), PatternName.create("Рис"))
        showScreen(loaded(project.copy(patternId = null)).copy(patterns = listOf(rice)))

        composeRule.onNodeWithContentDescription(text(R.string.project_menu)).performClick()
        composeRule.onNodeWithText(text(R.string.pattern_editor_open)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.pattern_choose)).performClick()
        composeRule.onNodeWithText("Рис").performClick()

        verify(exactly = 1) {
            viewModel.onAction(ProjectsContract.Action.AttachPattern(ProjectId.create(7L), rice.id))
        }
        composeRule.onNodeWithText("Рис").assertDoesNotExist()
    }

    /** Привязанную схему видно на карточке и можно отвязать. */
    @Test
    fun menuDetachesPattern() {
        showScreen(loaded(project.copy(patternName = "Коса")))
        composeRule.onNodeWithText("Коса", substring = true).assertIsDisplayed()

        composeRule.onNodeWithContentDescription(text(R.string.project_menu)).performClick()
        composeRule.onNodeWithText(text(R.string.pattern_choose)).performClick()
        composeRule.onNodeWithText(text(R.string.pattern_none)).performClick()

        verify(exactly = 1) { viewModel.onAction(ProjectsContract.Action.AttachPattern(ProjectId.create(7L), null)) }
    }

    /** Ошибка загрузки: кнопка повтора отправляет Retry. */
    @Test
    fun errorStateRetries() {
        showScreen(ProjectsContract.State(isLoading = false, errorRes = R.string.error_load_projects))

        composeRule.onNodeWithText(text(R.string.error_retry)).assertIsDisplayed().performClick()

        verify(exactly = 1) { viewModel.onAction(ProjectsContract.Action.Retry) }
    }

    /** Меню карточки ведёт к правке и к вопросу об удалении. */
    @Test
    fun menuOffersEditAndDelete() {
        showScreen(loaded(project))

        for (item in listOf(R.string.project_edit, R.string.project_delete)) {
            composeRule.onNodeWithContentDescription(text(R.string.project_menu)).performClick()
            composeRule.onNodeWithText(text(item)).performClick()
        }

        assertEquals(listOf(ProjectsDestination.EditProject(7L)), events)
        verify(exactly = 1) { viewModel.onAction(ProjectsContract.Action.RequestDeletion(project)) }
    }

    /** Вопрос называет проект и число сессий, а удаляет только согласие. */
    @Test
    fun deletionDialogNamesLosses() {
        showScreen(loaded(project).copy(deletion = ProjectsContract.ProjectDeletion(project, sessionCount = 3)))

        composeRule.onNodeWithText("3", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.action_delete)).performClick()

        verify(exactly = 1) { viewModel.onAction(ProjectsContract.Action.ConfirmDeletion) }
    }
}
