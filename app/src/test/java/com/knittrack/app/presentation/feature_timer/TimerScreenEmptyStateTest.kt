package com.knittrack.app.presentation.feature_timer

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.knittrack.app.R
import com.knittrack.app.presentation.ComposeUiTestBase
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Таймер без проектов и инвариант эффекта ошибки. */
class TimerScreenEmptyStateTest : ComposeUiTestBase() {

    private val viewModel = mockk<TimerViewModel>(relaxed = true)
    private var action = ""

    /** Без проектов есть переход к списку, где их можно создать. */
    @Test
    fun emptyStateOffersProjectsList() {
        every { viewModel.state } returns MutableStateFlow(TimerContract.State())
        every { viewModel.effect } returns emptyFlow()
        var navigations = 0
        composeRule.setContent {
            action = stringResource(R.string.open_projects_list)
            TimerScreen(
                viewModel = viewModel,
                permissionViewModel = mockk(),
                onNavigateToProjects = { navigations++ }
            )
        }

        composeRule.onNodeWithText(action).performClick()

        assertEquals(1, navigations)
    }

    /** `0` не является ресурсом: `getString(0)` уронил бы экран. */
    @Test
    fun errorEffectRejectsZeroResource() {
        assertThrows(IllegalArgumentException::class.java) { TimerContract.Effect.ShowError(0) }
    }
}
