package com.knittrack.app.presentation.common

import com.knittrack.app.presentation.ComposeUiTestBase
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Compose-тесты [EmptyStateView] на JVM (Robolectric).
 *
 * Служат эталоном инфраструктуры: `createComposeRule` + `ui-test-manifest`.
 */
class EmptyStateViewTest : ComposeUiTestBase() {

    /** Заголовок и описание отображаются; без `actionText` кнопки нет. */
    @Test
    fun showsTitleAndDescriptionWithoutActionButton() {
        composeRule.setContent {
            EmptyStateView(icon = Icons.Default.Add, title = "Пусто", description = "Добавьте проект")
        }

        composeRule.onNodeWithText("Пусто").assertIsDisplayed()
        composeRule.onNodeWithText("Добавьте проект").assertIsDisplayed()
        composeRule.onNodeWithText("Создать").assertDoesNotExist()
    }

    /** Кнопка действия показывается и вызывает `onActionClick` ровно один раз. */
    @Test
    fun actionButtonInvokesCallback() {
        var clicks = 0
        composeRule.setContent {
            EmptyStateView(
                icon = Icons.Default.Add,
                title = "Пусто",
                description = "Добавьте проект",
                actionText = "Создать",
                onActionClick = { clicks++ }
            )
        }

        composeRule.onNodeWithText("Создать").performClick()

        assertEquals(1, clicks)
    }
}
