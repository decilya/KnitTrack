package com.knittrack.app.presentation.feature_timer

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.knittrack.app.R
import com.knittrack.app.presentation.ComposeUiTestBase
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Test

/** Вибрация на таймере — только короткий отклик на +1 счётчика. */
class TimerScreenHapticsTest : ComposeUiTestBase() {

    private val performed = mutableListOf<HapticFeedbackType>()
    private val strings = mutableMapOf<Int, String>()
    private val timerViewModel = mockk<TimerViewModel>(relaxed = true)

    private fun showScreen(hapticsEnabled: Boolean = true) {
        every { timerViewModel.state } returns MutableStateFlow(
            TimerContract.State(currentPatternRowNumber = 1, hapticsEnabled = hapticsEnabled)
        )
        every { timerViewModel.effect } returns emptyFlow()
        val recorder = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                performed += hapticFeedbackType
            }
        }
        composeRule.setContent {
            listOf(R.string.reset, R.string.increase_stitch, R.string.decrease_stitch)
                .forEach { strings[it] = stringResource(it) }
            CompositionLocalProvider(LocalHapticFeedback provides recorder) {
                TimerScreen(viewModel = timerViewModel, permissionViewModel = mockk(relaxed = true))
            }
        }
    }

    /** Оба счётчика дают один короткий отклик на прибавление. */
    @Test
    fun countersTickOnIncrement() {
        showScreen()

        composeRule.onNodeWithText("+1").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription(strings.getValue(R.string.increase_stitch))
            .performScrollTo().performClick()

        assertEquals(List(2) { HapticFeedbackType.TextHandleMove }, performed)
    }

    /** Выключенная вибрация молчит и на счётчике. */
    @Test
    fun disabledHapticsAreSilent() {
        showScreen(hapticsEnabled = false)

        composeRule.onNodeWithText("+1").performScrollTo().performClick()

        assertEquals(emptyList<HapticFeedbackType>(), performed)
    }

    /** Остальные кнопки таймера не вибрируют. */
    @Test
    fun otherControlsAreSilent() {
        showScreen()

        composeRule.onNodeWithText(strings.getValue(R.string.reset)).performScrollTo().performClick()
        composeRule.onNodeWithContentDescription(strings.getValue(R.string.decrease_stitch))
            .performScrollTo().performClick()

        assertEquals(emptyList<HapticFeedbackType>(), performed)
    }
}
