package com.knittrack.app.presentation.feature_timer

import android.Manifest
import android.app.Application
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.knittrack.app.R
import com.knittrack.app.platform.service.TimerForegroundService
import com.knittrack.app.presentation.ComposeUiTestBase
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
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

    private fun showScreen(
        notificationsGranted: Boolean,
        effects: Flow<TimerContract.Effect> = emptyFlow()
    ) {
        every { timerViewModel.state } returns MutableStateFlow(TimerContract.State())
        every { timerViewModel.effect } returns effects
        every { permissionViewModel.isGranted() } returns notificationsGranted
        composeRule.setContent {
            startText = stringResource(R.string.start)
            TimerScreen(viewModel = timerViewModel, permissionViewModel = permissionViewModel)
        }
    }

    /** Разрешение не выдано: запрашивается POST_NOTIFICATIONS, таймер стартует. */
    @Test
    fun startWithoutPermissionRequestsNotificationsAndStartsTimer() {
        showScreen(notificationsGranted = false)

        composeRule.onNodeWithText(startText).performScrollTo().performClick()

        assertEquals(
            Manifest.permission.POST_NOTIFICATIONS,
            shadowOf(composeRule.activity).lastRequestedPermission?.requestedPermissions?.single()
        )
        verify(exactly = 1) { timerViewModel.onIntent(TimerContract.Intent.Start) }
    }

    /** Разрешение выдано: диалог не показывается, таймер стартует. */
    @Test
    fun startWithPermissionDoesNotRequestAndStartsTimer() {
        showScreen(notificationsGranted = true)

        composeRule.onNodeWithText(startText).performScrollTo().performClick()

        assertNull(shadowOf(composeRule.activity).lastRequestedPermission)
        verify(exactly = 1) { timerViewModel.onIntent(TimerContract.Intent.Start) }
    }

    /** Сервис с уведомлением поднимается, когда таймер действительно пошёл. */
    @Test
    fun timerStartedEffectStartsService() {
        showScreen(notificationsGranted = true, effects = flowOf(TimerContract.Effect.TimerStarted))
        composeRule.waitForIdle()

        assertEquals(TimerForegroundService::class.java.name, startedService())
    }

    /** Само нажатие Start сервис не поднимает: проект может быть не выбран. */
    @Test
    fun startClickAloneDoesNotStartService() {
        showScreen(notificationsGranted = true)

        composeRule.onNodeWithText(startText).performScrollTo().performClick()

        assertNull(startedService())
    }

    private fun startedService(): String? =
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedService?.component?.className
}
