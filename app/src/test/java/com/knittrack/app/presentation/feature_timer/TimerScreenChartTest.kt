package com.knittrack.app.presentation.feature_timer

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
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
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.presentation.ComposeUiTestBase
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Test

/** Ряд можно связать, не уходя со счётчика. */
class TimerScreenChartTest : ComposeUiTestBase() {

    private val viewModel = mockk<TimerViewModel>(relaxed = true)
    private val chart = Pattern(
        id = PatternId.create(1L),
        name = PatternName.create("Рис"),
        reading = PatternReading(Technique.KNITTING, PatternDirection.ALTERNATING, isReversible = false),
        content = PatternContent(
            rows = (1..30).map { PatternRow(PatternRowId.create(it.toLong()), RowNumber.create(it)) }
        )
    )

    /** Видны схема, номер и направление ряда, подсказка об изнаночной стороне и ряды всего проекта. */
    @Test
    fun currentRowIsExplained() {
        every { viewModel.state } returns MutableStateFlow(
            TimerContract.State(savedRowCount = 32, chart = chart, currentPatternRowNumber = 2)
        )
        every { viewModel.effect } returns emptyFlow()
        var texts = emptyList<String>()
        var chartLabel = ""
        var decrease = ""
        composeRule.setContent {
            chartLabel = stringResource(R.string.project_pattern, "Рис")
            decrease = stringResource(R.string.decrease_row_content_description)
            val direction = stringResource(R.string.direction_ltr)
            texts = listOf(
                stringResource(R.string.pattern_row_label_format, 2, 30, direction),
                stringResource(R.string.pattern_row_wrong_side),
                "32"
            )
            TimerScreen(viewModel = viewModel, permissionViewModel = mockk())
        }

        composeRule.onNodeWithContentDescription(chartLabel).assertExists()
        texts.forEach { composeRule.onNodeWithText(it).performScrollTo().assertExists() }
        composeRule.onNodeWithContentDescription(decrease).assertIsNotEnabled()
    }

    /** Схема выше окна: окно само встаёт на текущий ряд, а не на последний. */
    @Test
    fun chartIsScrolledToCurrentRow() {
        composeRule.setContent { ProjectChart(chart, chart.content.rows[14]) }
        composeRule.waitForIdle()

        val scroll = composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(VerticalScrollAxisRange))
            .onFirst().fetchSemanticsNode().config[VerticalScrollAxisRange]

        val middle = scroll.maxValue() / 2
        assertEquals(middle, scroll.value(), middle / 5)
    }
}
