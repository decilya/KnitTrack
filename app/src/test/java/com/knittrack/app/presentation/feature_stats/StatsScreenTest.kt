package com.knittrack.app.presentation.feature_stats

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.knittrack.app.R
import com.knittrack.app.domain.entity.DailyStat
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.KnittingPace
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.entity.SessionId
import com.knittrack.app.domain.model.ProjectStatistics
import com.knittrack.app.presentation.ComposeUiTestBase
import com.knittrack.app.presentation.feature_stats.StatsContract.Action
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Test

/** Статистика показывает дни и сессии текстом, сессию можно исправить и удалить. */
class StatsScreenTest : ComposeUiTestBase() {

    private val long = session(id = 1L, seconds = 5_400L, rows = 14)
    private val rowsOnly = session(id = 2L, seconds = 0L, rows = 3)
    private val viewModel = mockk<StatsViewModel>(relaxed = true)

    private fun session(id: Long, seconds: Long, rows: Int) = Session(
        id = SessionId.create(id), projectId = ProjectId.create(1L), startTimestamp = 0L, endTimestamp = 0L,
        durationSeconds = Duration.create(seconds), rowCount = RowCount.create(rows), updatedAt = 0L
    )

    private fun show(edited: Session? = null, rowsLeft: Int? = null, sessions: List<Session> = emptyList()) {
        val days = listOf(
            DailyStat(LocalDate.of(2026, 12, 22), listOf(long, rowsOnly)),
            DailyStat(LocalDate.of(2026, 12, 21), listOf(rowsOnly))
        )
        val statistics = ProjectStatistics(days, KnittingPace.of(sessions), rowsLeft?.let(RowCount::create))
        every { viewModel.state } returns
            MutableStateFlow(StatsContract.State(statistics, isLoading = false, edited = edited))
        every { viewModel.errors } returns emptyFlow()
        composeRule.setContent { StatsScreen(viewModel, onNavigateBack = {}) }
    }

    private fun text(id: Int, vararg args: Any) = composeRule.activity.getString(id, *args)

    /** Итог дня складывается из сессий; день без времени тоже виден. Нажатие на сессию открывает правку. */
    @Test
    fun daysAndSessionsAreShown() {
        show()

        composeRule.onNodeWithText(text(R.string.stats_day_summary, 1L, 30L, 17)).assertIsDisplayed()
        composeRule.onAllNodesWithText(text(R.string.stats_day_summary, 0L, 0L, 3)).onFirst().assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.stats_day_summary, 1L, 30L, 14)).performClick()

        verify { viewModel.onAction(Action.Edit(long)) }
    }

    /** Исправленные ряды сохраняются, нетронутое время остаётся точным. */
    @Test
    fun sessionIsCorrected() {
        show(edited = long)

        composeRule.onNodeWithText(text(R.string.card_rows)).performTextReplacement("12")
        composeRule.onNodeWithText(text(R.string.save)).performClick()

        verify { viewModel.onAction(Action.Correct(long, long.durationSeconds, RowCount.create(12))) }
    }

    /** Удаление переспрашивает. */
    @Test
    fun deletionIsConfirmed() {
        show(edited = long)

        composeRule.onNodeWithText(text(R.string.session_delete)).performClick()
        verify(exactly = 0) { viewModel.onAction(Action.Delete(long)) }
        composeRule.onAllNodesWithText(text(R.string.action_delete)).onLast().performClick()

        verify { viewModel.onAction(Action.Delete(long)) }
    }

    /** Видно, сколько ещё вязать: 14 рядов за полтора часа, осталось 28. */
    @Test
    fun forecastIsShown() {
        show(rowsLeft = 28, sessions = List(3) { long })

        composeRule.onNodeWithText(text(R.string.forecast_time_left, 3L, 0L)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.forecast_rows_left, 28)).assertIsDisplayed()
        val locale = composeRule.activity.resources.configuration.locales[0]
        val comma = DecimalFormatSymbols.getInstance(locale).decimalSeparator
        composeRule.onNodeWithText(text(R.string.forecast_pace, "9${comma}3")).assertIsDisplayed()
    }

    /** Нет цели и темпа — сказано, чего не хватает. */
    @Test
    fun missingForecastIsExplained() {
        show()

        composeRule.onNodeWithText(text(R.string.forecast_no_target)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.forecast_no_pace, 3)).assertIsDisplayed()
    }
}
