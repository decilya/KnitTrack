package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.knittrack.app.R
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import com.knittrack.app.presentation.ComposeUiTestBase
import org.junit.Assert.assertEquals
import org.junit.Test

/** Список операций: замена долгому тапу для TalkBack. */
class OperationListActionTest : ComposeUiTestBase() {

    private val intents = mutableListOf<PatternEditorContract.Intent>()
    private val operation = PatternOperation(
        patternRowId = PatternRowId.create(1L),
        columnStart = ColumnStart.create(2),
        symbol = Symbol(code = "K", displayName = "Лицевая", textGlyph = "V", category = SymbolCategory.STANDARD)
    )
    private val row = PatternRow(
        id = PatternRowId.create(1L), rowNumber = RowNumber.create(4), operations = listOf(operation)
    )
    private var rowLabel = ""
    private var operationLabel = ""

    private fun openList() {
        var open = ""
        composeRule.setContent {
            open = stringResource(R.string.pattern_editor_operations_open)
            rowLabel = stringResource(R.string.pattern_editor_row_prefix, 4)
            operationLabel = stringResource(R.string.pattern_editor_operations_item, 3, "V " + stringResource(R.string.symbol_knit))
            OperationListAction(PatternContent(rows = listOf(row))) { intents += it }
        }
        composeRule.onNodeWithContentDescription(open).performClick()
    }

    /** Выбор операции открывает её редактор. */
    @Test
    fun operationClickEditsOperation() {
        openList()

        composeRule.onNodeWithText(operationLabel).performClick()

        assertEquals(listOf<PatternEditorContract.Intent>(PatternEditorContract.Intent.EditOperation(operation)), intents)
    }

    /** Выбор заголовка ряда открывает редактор ряда. */
    @Test
    fun rowClickEditsRow() {
        openList()

        composeRule.onNodeWithText(rowLabel).performClick()

        assertEquals(listOf<PatternEditorContract.Intent>(PatternEditorContract.Intent.EditRow(row)), intents)
    }
}
