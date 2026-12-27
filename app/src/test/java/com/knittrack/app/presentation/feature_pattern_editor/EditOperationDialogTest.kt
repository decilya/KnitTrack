package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.knittrack.app.R
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import com.knittrack.app.presentation.ComposeUiTestBase
import org.junit.Assert.assertEquals
import org.junit.Test

/** Compose-тесты [EditOperationDialog]: валидация ввода и подтверждение удаления. */
class EditOperationDialogTest : ComposeUiTestBase() {

    private val events = mutableListOf<String>()
    private var ok = ""
    private var colorError = ""
    private var red = ""
    private var delete = ""
    private var deleteConfirm = ""

    private val symbol =
        Symbol(code = "K", displayName = "Лицевая", textGlyph = "V", category = SymbolCategory.STANDARD)

    private fun showDialog() {
        composeRule.setContent {
            ok = stringResource(R.string.pattern_editor_ok)
            colorError = stringResource(R.string.pattern_editor_edit_operation_color_invalid)
            red = stringResource(R.string.color_red)
            delete = stringResource(R.string.pattern_editor_edit_operation_delete)
            deleteConfirm = stringResource(R.string.action_delete)
            EditOperationDialog(
                operation = PatternOperation(PatternRowId.create(1L), ColumnStart.create(0), symbol),
                legend = setOf(symbol),
                onDismiss = {},
                onUpdate = { code, columns, rows, color ->
                    events += "$code:${columns?.value}:${rows?.value}:$color"
                },
                onDelete = { events += "delete" }
            )
        }
    }

    /** Поля по порядку: ширина, высота, цвет. */
    private fun field(index: Int) = composeRule.onAllNodes(hasSetTextAction())[index]

    /** Пустые поля означают «без переопределений». */
    @Test
    fun emptyFieldsUpdateWithoutOverrides() {
        showDialog()

        composeRule.onNodeWithText(ok).performClick()

        assertEquals(listOf("K:null:null:null"), events)
    }

    /** Готовый цвет назван словом: на слух кружки иначе не различить. */
    @Test
    fun presetColorIsNamed() {
        showDialog()

        composeRule.onNodeWithContentDescription(red).performScrollTo().performClick()
        composeRule.onNodeWithText(ok).performClick()

        assertEquals(listOf("K:null:null:#FF0000"), events)
    }

    /** Операция удаляется только после подтверждения. */
    @Test
    fun deletionIsConfirmed() {
        showDialog()
        composeRule.onNodeWithText(delete).performClick()
        assertEquals(emptyList<String>(), events)

        composeRule.onAllNodesWithText(deleteConfirm).onLast().performClick()

        assertEquals(listOf("delete"), events)
    }

    /** Нулевая ширина не должна молча превращаться в «без переопределения». */
    @Test
    fun invalidSpanDisablesConfirm() {
        showDialog()
        composeRule.onNodeWithText(ok).assertIsEnabled()

        field(0).performTextInput("0")

        composeRule.onNodeWithText(ok).assertIsNotEnabled()
    }

    /** Ошибку цвета можно прокрутить в видимую область на малом экране. */
    @Test
    fun colorErrorIsReachableByScroll() {
        showDialog()

        field(2).performScrollTo().performTextInput("red")

        composeRule.onNodeWithText(colorError, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }
}
