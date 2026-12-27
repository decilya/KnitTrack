package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.knittrack.app.R
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.presentation.ComposeUiTestBase
import org.junit.Assert.assertEquals
import org.junit.Test

/** Compose-тесты [RowEditorSheet] и [LegendEditorSheet]. */
class PatternEditorSheetsTest : ComposeUiTestBase() {

    private val events = mutableListOf<String>()
    private val strings = mutableMapOf<Int, String>()

    private val row = PatternRow(id = PatternRowId.create(1L), rowNumber = RowNumber.create(2))

    private val custom = Symbol(
        code = "my", displayName = "Мой", textGlyph = "@", category = SymbolCategory.CUSTOM
    )

    private val pattern = Pattern(
        id = PatternId.create(1L),
        name = PatternName.create("Схема"),
        reading = PatternReading(
            technique = Technique.KNITTING,
            direction = PatternDirection.LTR,
            isReversible = false
        ),
        content = PatternContent(
            legend = setOf(custom)
        )
    )

    private fun text(id: Int) = strings.getValue(id)

    @androidx.compose.runtime.Composable
    private fun LoadStrings() {
        listOf(
            R.string.pattern_editor_ok,
            R.string.action_delete,
            R.string.pattern_editor_row_editor_delete,
            R.string.pattern_editor_legend_delete,
            R.string.pattern_editor_legend_add
        ).forEach { strings[it] = stringResource(it) }
    }

    private fun showRowSheet() {
        composeRule.setContent {
            LoadStrings()
            RowEditorSheet(
                row = row,
                onDismiss = {},
                onMove = { events += "move:${it.value}" },
                onDelete = { events += "delete" }
            )
        }
    }

    private fun showLegend(showAddButton: Boolean = true) {
        composeRule.setContent {
            LoadStrings()
            LegendEditorSheet(
                pattern = pattern,
                showAddButton = showAddButton,
                callbacks = LegendEditorCallbacks(
                    onAddSymbol = { code, name, glyph, span -> events += "add:$code:$name:$glyph:${span.value}" },
                    onDeleteSymbol = { events += "delete:$it" },
                    onDismiss = {}
                )
            )
        }
    }

    private fun field(index: Int) = composeRule.onAllNodes(hasSetTextAction())[index]

    /** Новый номер ряда передаётся в `onMove`. */
    @Test
    fun rowSheetMovesRow() {
        showRowSheet()
        field(0).performTextClearance()
        field(0).performTextInput("5")

        composeRule.onNodeWithText(text(R.string.pattern_editor_ok)).performClick()

        assertEquals(listOf("move:5"), events)
    }

    /** Нулевой номер ряда не передаётся. */
    @Test
    fun rowSheetIgnoresInvalidNumber() {
        showRowSheet()
        field(0).performTextClearance()
        field(0).performTextInput("0")

        composeRule.onNodeWithText(text(R.string.pattern_editor_ok)).performClick()

        assertEquals(emptyList<String>(), events)
    }

    /** Удаление ряда требует подтверждения. */
    @Test
    fun rowSheetDeletesOnlyAfterConfirmation() {
        showRowSheet()
        composeRule.onNodeWithText(text(R.string.pattern_editor_row_editor_delete)).performClick()
        assertEquals(emptyList<String>(), events)

        composeRule.onNodeWithText(text(R.string.action_delete)).performClick()

        assertEquals(listOf("delete"), events)
    }

    /** Пользовательский символ удаляется по коду. */
    @Test
    fun legendDeletesCustomSymbol() {
        showLegend()

        composeRule.onNodeWithContentDescription(text(R.string.pattern_editor_legend_delete)).performClick()

        assertEquals(listOf("delete:my"), events)
    }

    /** Без настройки кнопка добавления скрыта. */
    @Test
    fun legendHidesAddButton() {
        showLegend(showAddButton = false)

        composeRule.onNodeWithText(text(R.string.pattern_editor_legend_add)).assertDoesNotExist()
    }

    /** Диалог добавления передаёт поля; ширина по умолчанию — 1. */
    @Test
    fun legendAddsSymbol() {
        showLegend()
        composeRule.onNodeWithText(text(R.string.pattern_editor_legend_add)).performClick()
        field(0).performTextInput("k3")
        field(1).performTextInput("Три")
        field(2).performTextInput("#")

        composeRule.onNodeWithText(text(R.string.pattern_editor_ok)).performClick()

        assertEquals(listOf("add:k3:Три:#:1"), events)
    }

    /** Незаполненный символ и неверная ширина не добавляются, и кнопка это показывает. */
    @Test
    fun incompleteSymbolCannotBeAdded() {
        showLegend()
        composeRule.onNodeWithText(text(R.string.pattern_editor_legend_add)).performClick()
        val ok = composeRule.onNodeWithText(text(R.string.pattern_editor_ok))
        field(0).performTextInput("k3")
        field(1).performTextInput("Три")
        ok.assertIsNotEnabled()

        field(2).performTextInput("#")
        ok.assertIsEnabled()

        field(3).performTextInput("x")
        ok.assertIsNotEnabled()
    }
}
