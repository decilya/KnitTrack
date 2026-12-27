package com.knittrack.app.presentation.feature_timer

import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.knittrack.app.R
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.RecordMetadata
import com.knittrack.app.presentation.ComposeUiTestBase
import io.mockk.every
import io.mockk.mockk
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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

    /** Безымянный проект подписан на языке приложения, как и в списке. */
    @Test
    fun unnamedProjectIsLocalized() {
        val unnamed = Project(
            id = ProjectId.create(1L),
            name = ProjectName.DEFAULT,
            category = Category.KNITTING,
            metadata = RecordMetadata(createdAt = 0L, updatedAt = 0L, syncStatus = SyncStatus.PENDING)
        )
        every { viewModel.state } returns MutableStateFlow(TimerContract.State(projectId = 1L, projects = listOf(unnamed)))
        every { viewModel.effect } returns emptyFlow()
        composeRule.setContent {
            val russian = Configuration(LocalConfiguration.current).apply { setLocale(Locale.forLanguageTag("ru")) }
            val context = LocalContext.current.createConfigurationContext(russian)
            CompositionLocalProvider(LocalConfiguration provides russian, LocalResources provides context.resources) {
                action = stringResource(R.string.project_untitled)
                TimerScreen(viewModel = viewModel, permissionViewModel = mockk())
            }
        }

        assertNotEquals(ProjectName.DEFAULT.value, action)
        composeRule.onNodeWithText(action).assertExists()
    }

    /** `0` не является ресурсом: `getString(0)` уронил бы экран. */
    @Test
    fun errorEffectRejectsZeroResource() {
        assertThrows(IllegalArgumentException::class.java) { TimerContract.Effect.ShowError(0) }
    }
}
