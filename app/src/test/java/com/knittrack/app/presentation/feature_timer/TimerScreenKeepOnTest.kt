package com.knittrack.app.presentation.feature_timer

import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import com.knittrack.app.presentation.ComposeUiTestBase
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Экран не гаснет только на счётчике и только пока это включено. */
class TimerScreenKeepOnTest : ComposeUiTestBase() {

    private val timerState = MutableStateFlow(TimerContract.State())
    private val timerViewModel = mockk<TimerViewModel>(relaxed = true) {
        every { state } returns timerState
        every { effect } returns emptyFlow()
    }

    /** Выключатель действует сразу, а уход со счётчика возвращает обычное поведение. */
    @Test
    fun screenStaysOnOnlyOnCounter() {
        var isCounterOpen by mutableStateOf(true)
        lateinit var view: View
        composeRule.setContent {
            view = LocalView.current
            if (isCounterOpen) TimerScreen(viewModel = timerViewModel, permissionViewModel = mockk(relaxed = true))
        }
        composeRule.waitForIdle()
        assertTrue(view.keepScreenOn)

        timerState.value = TimerContract.State(keepScreenOn = false)
        composeRule.waitForIdle()
        assertFalse(view.keepScreenOn)

        timerState.value = TimerContract.State(keepScreenOn = true)
        composeRule.waitForIdle()
        isCounterOpen = false
        composeRule.waitForIdle()
        assertFalse(view.keepScreenOn)
    }
}
