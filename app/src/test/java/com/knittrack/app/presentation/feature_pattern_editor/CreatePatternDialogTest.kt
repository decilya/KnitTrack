package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.presentation.ComposeUiTestBase
import com.knittrack.app.presentation.common.labelRes
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.res.stringResource
import com.knittrack.app.R
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.domain.service.CreatePatternParams
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Compose-тесты [CreatePatternDialog]: валидация ввода и передача параметров. */
class CreatePatternDialogTest : ComposeUiTestBase() {

    private var created: CreatePatternParams? = null

    // Строки читаются теми же ресурсами, что видит Compose: тест не зависит от локали
    // JVM по умолчанию, которую могут изменить другие тесты в общем прогоне.
    private var okText = ""
    private var errorText = ""

    private fun showDialog() {
        composeRule.setContent {
            okText = stringResource(R.string.pattern_editor_ok)
            errorText = stringResource(R.string.pattern_editor_create_error, PatternContent.MAX_ROWS)
            CreatePatternDialog(onDismiss = {}, onCreate = { created = it })
        }
    }

    private fun nameField() = composeRule.onAllNodes(hasSetTextAction())[0]

    private fun rowCountField() = composeRule.onAllNodes(hasSetTextAction())[1]

    /** Текст ошибки можно прокрутить в видимую область даже на малом экране. */
    private fun assertErrorShown() {
        composeRule.onNodeWithText(errorText).performScrollTo().assertIsDisplayed()
    }

    /** Техники и направления подписаны локализованно, а не именами enum. */
    @Test
    fun optionsUseLocalizedLabels() {
        var labels = emptyList<String>()
        composeRule.setContent {
            labels = Technique.entries.map { stringResource(it.labelRes) } +
                PatternDirection.entries.map { stringResource(it.labelRes) }
            CreatePatternDialog(onDismiss = {}, onCreate = {})
        }

        labels.forEach { composeRule.onNodeWithText(it).assertExists() }
        composeRule.onNodeWithText("CROSS_STITCH").assertDoesNotExist()
    }

    /** Пустое имя: показывается ошибка, `onCreate` не вызывается. */
    @Test
    fun emptyNameShowsErrorAndDoesNotCreate() {
        showDialog()

        composeRule.onNodeWithText(okText).performClick()

        assertErrorShown()
        assertNull(created)
    }

    /** Нулевое количество рядов невалидно, даже при корректном имени. */
    @Test
    fun zeroRowCountShowsErrorAndDoesNotCreate() {
        showDialog()
        nameField().performTextInput("Свитер")
        rowCountField().performTextClearance()
        rowCountField().performTextInput("0")

        composeRule.onNodeWithText(okText).performClick()

        assertErrorShown()
        assertNull(created)
    }

    /** Валидный ввод: `onCreate` получает обрезанное имя, 1 ряд и значения по умолчанию. */
    @Test
    fun validInputCreatesPatternWithDefaults() {
        showDialog()
        nameField().performTextInput("  Свитер  ")

        composeRule.onNodeWithText(okText).performClick()

        val params = created
        assertEquals("Свитер", params?.name?.value)
        assertEquals(1, params?.rowCount?.value)
        assertEquals(Technique.KNITTING, params?.technique)
        assertEquals(PatternDirection.ALTERNATING, params?.direction)
    }
}
