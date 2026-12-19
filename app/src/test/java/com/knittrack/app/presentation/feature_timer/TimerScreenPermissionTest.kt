package com.knittrack.app.presentation.feature_timer

import android.Manifest
import android.app.Application
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.knittrack.app.R
import com.knittrack.app.platform.service.TimerForegroundService
import com.knittrack.app.presentation.ComposeUiTestBase
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.robolectric.Shadows.shadowOf

/**
 * Compose-тесты permission flow [TimerScreen] (TECHDEBT P1-5): при нажатии Start
 * запрашивается POST_NOTIFICATIONS, если оно не выдано, а таймер стартует в любом случае.
 */
class TimerScreenPermissionTest : ComposeUiTestBase() {

    private val timerViewModel = mockk<TimerViewModel>(relaxed = true)
    private val permissionViewModel = mockk<PermissionViewModel>()
    private var startText = ""

    private fun showScreen(notificationsGranted: Boolean) {
        every { timerViewModel.state } returns MutableStateFlow(TimerContract.State())
        every { timerViewModel.effect } returns emptyFlow()
        every { permissionViewModel.isGranted() } returns notificationsGranted
        composeRule.setContent {
            startText = stringResource(R.string.start)
            TimerScreen(viewModel = timerViewModel, permissionViewModel = permissionViewModel)
        }
    }

    /** Разрешение не выдано: запрашивается POST_NOTIFICATIONS, сервис и таймер стартуют. */
    @Test
    fun startWithoutPermissionRequestsNotificationsAndStartsTimer() {
        showScreen(notificationsGranted = false)

        composeRule.onNodeWithText(startText).performClick()

        assertEquals(
            Manifest.permission.POST_NOTIFICATIONS,
            shadowOf(composeRule.activity).lastRequestedPermission?.requestedPermissions?.single()
        )
        assertServiceStarted()
        verify(exactly = 1) { timerViewModel.onIntent(TimerContract.Intent.Start) }
    }

    /** Разрешение выдано: диалог не показывается, таймер стартует. */
    @Test
    fun startWithPermissionDoesNotRequestAndStartsTimer() {
        showScreen(notificationsGranted = true)

        composeRule.onNodeWithText(startText).performClick()

        assertNull(shadowOf(composeRule.activity).lastRequestedPermission)
        assertServiceStarted()
        verify(exactly = 1) { timerViewModel.onIntent(TimerContract.Intent.Start) }
    }

    private fun assertServiceStarted() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val intent = shadowOf(app).nextStartedService
        assertEquals(TimerForegroundService.ACTION_START, intent?.action)
    }
}
