package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.PatternContent
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.presentation.ComposeUiTestBase
import org.junit.Assert.assertEquals
import org.junit.Test

/** Жесты [PatternCanvas]: тап, долгий тап и панорамирование не мешают друг другу. */
class PatternCanvasGestureTest : ComposeUiTestBase() {

    private val events = mutableListOf<String>()

    private val pattern = Pattern(
        id = PatternId.create(1L),
        name = PatternName.create("Схема"),
        reading = PatternReading(
            technique = Technique.KNITTING,
            direction = PatternDirection.LTR,
            isReversible = false
        ),
        content = PatternContent(
            rows = listOf(
            PatternRow(PatternRowId.create(1L), RowNumber.create(1)),
            PatternRow(PatternRowId.create(2L), RowNumber.create(2))
        )
        )
    )

    private fun showCanvas() {
        composeRule.setContent {
            PatternCanvas(
                pattern = pattern,
                state = PatternEditorContract.State(
                    selection = PatternEditorContract.SelectionState(isStickyMode = false)
                ),
                callbacks = PatternEditorCallbacks(
                    onIntent = {},
                    onCellTap = { row, column -> events += "tap:${row.value}:${column.value}" },
                    onCellLongPress = { row, column -> events += "long:${row.value}:${column.value}" }
                ),
                modifier = Modifier.size(300.dp).testTag(TAG)
            )
        }
    }

    /** Центр клетки: холст 300dp, заголовок 40dp, клетка 32dp, первый ряд у нижнего края. */
    private fun TouchInjectionScope.cell(column: Int, row: Int): Offset =
        Offset((40 + 32 * column + 16).dp.toPx(), (300 - 32 * row - 16).dp.toPx())

    private fun gesture(block: TouchInjectionScope.() -> Unit) {
        composeRule.onNodeWithTag(TAG).performTouchInput(block)
        composeRule.waitForIdle()
    }

    /** Тап сообщает клетку под пальцем. */
    @Test
    fun tapReportsCell() {
        showCanvas()

        gesture { click(cell(column = 2, row = 1)) }

        assertEquals(listOf("tap:2:2"), events)
    }

    /** Долгий тап не порождает обычный тап. */
    @Test
    fun longPressReportsOnlyLongPress() {
        showCanvas()

        gesture { longClick(cell(column = 0, row = 0)) }

        assertEquals(listOf("long:1:0"), events)
    }

    /** Панорамирование не считается тапом. */
    @Test
    fun dragIsNotATap() {
        showCanvas()

        gesture { swipe(cell(column = 3, row = 1), cell(column = 1, row = 1)) }

        assertEquals(emptyList<String>(), events)
    }

    /** После панорамирования тап учитывает смещение холста. */
    @Test
    fun tapAfterPanUsesOffset() {
        showCanvas()
        gesture {
            down(cell(column = 4, row = 1))
            moveTo(cell(column = 3, row = 1))
            moveTo(cell(column = 2, row = 1))
            up()
        }
        events.clear()

        gesture { click(cell(column = 1, row = 0)) }

        assertEquals(1, events.size)
        assertEquals(true, events.single().startsWith("tap:1:") && events.single() != "tap:1:1")
    }

    private companion object {
        const val TAG = "canvas"
    }
}
