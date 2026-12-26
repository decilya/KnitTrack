package com.knittrack.app.presentation.feature_card

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.knittrack.app.R
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.MeasurementAxis
import com.knittrack.app.presentation.ComposeUiTestBase
import com.knittrack.app.presentation.feature_card.CraftCardContract.State
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Test

/** Экран карточки: расчёт виден сразу, поля зависят от вида работы. */
class CraftCardScreenTest : ComposeUiTestBase() {

    private val viewModel = mockk<CraftCardViewModel>(relaxed = true)
    private val form = CardForm(
        swatchSide = "1",
        beforeWash = GaugeForm("2", "3"),
        measurements = listOf(MeasurementForm("Обхват", MeasurementAxis.WIDTH, "30"))
    )
    private var closed = 0

    private fun show(state: State) {
        every { viewModel.state } returns MutableStateFlow(state)
        every { viewModel.effect } returns emptyFlow()
        composeRule.setContent { CraftCardScreen(viewModel) { closed++ } }
    }

    private fun text(id: Int, vararg args: Any) = composeRule.activity.getString(id, *args)

    private fun plural(id: Int, count: Int) = composeRule.activity.resources.getQuantityString(id, count, count)

    /** У вязания спицами видны петли по мерке, стирка и растяжение. */
    @Test
    fun knittingShowsStitches() {
        show(State(Category.KNITTING, form, saved = form))

        composeRule.onNodeWithText(plural(R.plurals.card_result_stitches, 60)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.card_after_wash)).assertExists()
        composeRule.onNodeWithText(text(R.string.card_stretch)).assertExists()
    }

    /** У бисера спрашивают размер бусин и не спрашивают стирку, растяжение и пятку. */
    @Test
    fun beadingAsksForBeads() {
        show(State(Category.BEADING, form, saved = form))

        composeRule.onNodeWithText(plural(R.plurals.card_result_beads, 60)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.card_bead_size)).assertExists()
        listOf(R.string.card_after_wash, R.string.card_stretch, R.string.card_heel).forEach {
            composeRule.onNodeWithText(text(it)).assertDoesNotExist()
        }
    }

    /** Выход без правок закрывает экран, с правками — сначала спрашивает. */
    @Test
    fun unsavedChangesAreAsked() {
        show(State(form = form, saved = CardForm()))

        composeRule.onNodeWithContentDescription(text(R.string.action_back)).performClick()
        assertEquals(0, closed)
        composeRule.onNodeWithText(text(R.string.card_discard)).performClick()
        assertEquals(1, closed)
    }
}
