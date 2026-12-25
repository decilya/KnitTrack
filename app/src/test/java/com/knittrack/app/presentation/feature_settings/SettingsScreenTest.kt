package com.knittrack.app.presentation.feature_settings

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.knittrack.app.R
import com.knittrack.app.core.localization.LanguageOption
import com.knittrack.app.presentation.ComposeUiTestBase
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Test

/** Compose-тесты [SettingsScreen]. */
class SettingsScreenTest : ComposeUiTestBase() {

    private val viewModel = mockk<SettingsViewModel>(relaxed = true)
    private var importText = ""

    /** Нижние настройки достижимы прокруткой, даже когда список не помещается на экран. */
    @Test
    fun bottomActionsAreReachableByScroll() {
        val languages = List(30) { LanguageOption("l$it", "Язык $it") }
        every { viewModel.state } returns MutableStateFlow(
            SettingsContract.State(isLoading = false, supportedLanguages = languages)
        )
        every { viewModel.effect } returns emptyFlow()
        composeRule.setContent {
            importText = stringResource(R.string.settings_import_data)
            SettingsScreen(viewModel = viewModel, onNavigateBack = {})
        }

        composeRule.onNodeWithText(importText).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Язык 29").performScrollTo().performClick()

        verify { viewModel.onAction(SettingsContract.Action.ChangeLanguage("l29")) }
    }
}
