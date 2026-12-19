package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.presentation.ComposeUiTestBase
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.res.stringResource
import com.knittrack.app.R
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
            errorText = stringResource(R.string.pattern_editor_create_error)
            CreatePatternDialog(onDismiss = {}, onCreate = { created = it })
        }
    }

    private fun nameField() = composeRule.onAllNodes(hasSetTextAction())[0]

    private fun rowCountField() = composeRule.onAllNodes(hasSetTextAction())[1]

    /**
     * Проверяет наличие текста ошибки в дереве семантики. `assertIsDisplayed`
     * не годится: на экране Robolectric по умолчанию (320x470dp) нижняя часть
     * диалога с длинным списком RadioButton обрезается и не считается видимой.
     */
    private fun assertErrorShown() {
        composeRule.onNodeWithText(errorText).assertExists()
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
        assertEquals(PatternDirection.LTR, params?.direction)
    }
}
