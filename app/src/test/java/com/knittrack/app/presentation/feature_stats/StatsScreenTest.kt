package com.knittrack.app.presentation.feature_stats

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.knittrack.app.R
import com.knittrack.app.presentation.ComposeUiTestBase
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Test

/** Compose-тесты [StatsScreen]: пустое состояние и ошибка загрузки. */
class StatsScreenTest : ComposeUiTestBase() {

    private val viewModel = mockk<StatsViewModel>(relaxed = true)
    private var text = ""

    private fun show(state: StatsContract.State, textRes: Int) {
        every { viewModel.state } returns MutableStateFlow(state)
        composeRule.setContent {
            text = stringResource(textRes)
            StatsScreen(viewModel = viewModel, onNavigateBack = {})
        }
    }

    /** Без сессий показывается пустое состояние. */
    @Test
    fun noSessionsShowsEmptyState() {
        show(StatsContract.State(isLoading = false), R.string.no_stats_title)

        composeRule.onNodeWithText(text).assertIsDisplayed()
    }

    /** Из ошибки загрузки можно повторить. */
    @Test
    fun errorOffersRetry() {
        show(StatsContract.State(isLoading = false, errorRes = R.string.no_stats_title), R.string.error_retry)

        composeRule.onNodeWithText(text).performClick()

        verify { viewModel.onAction(StatsContract.Action.Retry) }
    }
}
