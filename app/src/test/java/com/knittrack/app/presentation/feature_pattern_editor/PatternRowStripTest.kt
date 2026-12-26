package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performTouchInput
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.presentation.ComposeUiTestBase
import com.knittrack.app.presentation.feature_pattern_editor.PatternEditorContract.Intent
import org.junit.Assert.assertEquals
import org.junit.Test

/** Перенос ряда: один перенос на жест и действия для TalkBack. */
class PatternRowStripTest : ComposeUiTestBase() {

    private val intents = mutableListOf<Intent>()
    private val handles get() = composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))

    private fun rowId(number: Int) = PatternRowId.create(100L + number)

    private fun showRows(isBusy: Boolean = false) {
        val rows = List(3) { PatternRow(id = rowId(it + 1), rowNumber = RowNumber.create(it + 1)) }
        composeRule.setContent {
            PatternRowStrip(rows, selectedRowId = null, isBusy = isBusy, onIntent = { intents += it })
        }
    }

    private fun actionsOf(index: Int) =
        handles.fetchSemanticsNodes()[index].config[SemanticsActions.CustomActions]

    /** Протяжка через два ряда — один перенос на итоговое место, а не по одному на каждый обмен. */
    @Test
    fun dragSendsSingleMove() {
        showRows()

        handles[0].performTouchInput {
            down(center)
            repeat(DRAG_STEPS) { moveBy(Offset(width.toFloat(), 0f)) }
            up()
        }
        composeRule.waitForIdle()

        assertEquals(listOf<Intent>(Intent.UpdateRowNumber(rowId(1), RowNumber.create(3))), intents)
    }

    /** TalkBack переносит ряд на одну позицию выше или ниже. */
    @Test
    fun accessibilityActionsMoveRow() {
        showRows()

        composeRule.runOnIdle { actionsOf(1).forEach { it.action() } }

        assertEquals(
            listOf<Intent>(
                Intent.UpdateRowNumber(rowId(2), RowNumber.create(1)),
                Intent.UpdateRowNumber(rowId(2), RowNumber.create(3))
            ),
            intents
        )
    }

    /** Крайним рядам предлагается только возможное направление. */
    @Test
    fun edgeRowsOfferOneDirection() {
        showRows()

        composeRule.runOnIdle { assertEquals(listOf(1, 2, 1), List(3) { actionsOf(it).size }) }
    }

    private companion object {
        const val DRAG_STEPS = 12
    }
}
