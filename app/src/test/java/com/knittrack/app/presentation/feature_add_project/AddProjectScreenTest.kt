package com.knittrack.app.presentation.feature_add_project

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.onNodeWithText
import com.knittrack.app.R
import com.knittrack.app.presentation.ComposeUiTestBase
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.shadows.ShadowToast

/** Compose-тесты [AddProjectScreen]: ошибки полей и сохранения видны пользователю. */
class AddProjectScreenTest : ComposeUiTestBase() {

    private val viewModel = mockk<AddProjectViewModel>(relaxed = true)
    private var saveError = ""
    private var nameError = ""

    /** Ошибка поля рисуется текстом, ошибка сохранения — всплывающим сообщением. */
    @Test
    fun showsFieldAndSaveErrors() {
        every { viewModel.state } returns
            MutableStateFlow(AddProjectContract.State(nameError = R.string.error_project_name_empty))
        every { viewModel.effect } returns
            flowOf(AddProjectContract.Effect.ShowError(R.string.error_project_save))

        composeRule.setContent {
            saveError = stringResource(R.string.error_project_save)
            nameError = stringResource(R.string.error_project_name_empty)
            AddProjectScreen(viewModel = viewModel, onNavigateBack = {}, onProjectSaved = {}, onFillCard = {})
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(nameError).assertExists()
        assertEquals(saveError, ShadowToast.getTextOfLatestToast())
    }
}
