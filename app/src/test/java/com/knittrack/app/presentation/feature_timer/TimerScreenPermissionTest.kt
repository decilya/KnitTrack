package com.knittrack.app.presentation.feature_timer

import android.Manifest
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import com.knittrack.app.R
import com.knittrack.app.presentation.ComposeUiTestBase
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Запрос разрешения на уведомления при запуске таймера с [TimerScreen]. */
class TimerScreenPermissionTest : ComposeUiTestBase() {

    private val timerViewModel = mockk<TimerViewModel>(relaxed = true)
    private val permissionViewModel = mockk<PermissionViewModel>()
    private val systemDialog = SystemDialog()
    private var startText = ""

    private fun showScreen(notificationsGranted: Boolean) {
        every { timerViewModel.state } returns MutableStateFlow(TimerContract.State())
        every { timerViewModel.effect } returns emptyFlow()
        every { permissionViewModel.isGranted() } returns notificationsGranted
        composeRule.setContent {
            startText = stringResource(R.string.start)
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides systemDialog) {
                TimerScreen(viewModel = timerViewModel, permissionViewModel = permissionViewModel)
            }
        }
    }

    private fun clickStart() {
        composeRule.onNodeWithText(startText).performScrollTo().performClick()
    }

    /** Разрешения нет: сначала вопрос, а таймер идёт после ответа, даже если это отказ. */
    @Test
    fun timerStartsAfterAnswerEvenIfDenied() {
        showScreen(notificationsGranted = false)

        clickStart()
        assertEquals(Manifest.permission.POST_NOTIFICATIONS, systemDialog.requested)
        verify(exactly = 0) { timerViewModel.onIntent(TimerContract.Intent.Start) }

        composeRule.runOnUiThread { systemDialog.answer(granted = false) }
        verify(exactly = 1) { timerViewModel.onIntent(TimerContract.Intent.Start) }
    }

    /** Разрешение есть: таймер идёт сразу, без вопросов. */
    @Test
    fun timerStartsAtOnceWithPermission() {
        showScreen(notificationsGranted = true)

        clickStart()

        assertNull(systemDialog.requested)
        verify(exactly = 1) { timerViewModel.onIntent(TimerContract.Intent.Start) }
    }

    /** Системный диалог, на который отвечает тест. */
    private class SystemDialog : ActivityResultRegistryOwner {
        var requested: Any? = null
            private set
        private var requestCode: Int? = null

        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?
            ) {
                requested = input
                this@SystemDialog.requestCode = requestCode
            }
        }

        /** Отвечает на последний запрос. */
        fun answer(granted: Boolean) {
            activityResultRegistry.dispatchResult(checkNotNull(requestCode), granted)
        }
    }
}
