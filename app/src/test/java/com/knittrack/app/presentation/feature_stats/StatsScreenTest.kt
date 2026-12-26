package com.knittrack.app.presentation.feature_stats

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import com.knittrack.app.R
import com.knittrack.app.domain.entity.DailyStat
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.presentation.ComposeUiTestBase
import io.mockk.every
import io.mockk.mockk
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Test

/** Экран статистики показывает время и ряды каждого дня текстом. */
class StatsScreenTest : ComposeUiTestBase() {

    /** День без времени тоже виден: в нём считали только ряды. */
    @Test
    fun eachDayShowsTimeAndRows() {
        val viewModel = mockk<StatsViewModel> {
            every { state } returns MutableStateFlow(
                StatsContract.State(
                    dailyStats = listOf(
                        DailyStat(LocalDate.of(2026, 12, 22), Duration.create(5400L), RowCount.create(14)),
                        DailyStat(LocalDate.of(2026, 12, 21), Duration.ZERO, RowCount.create(3))
                    ),
                    isLoading = false
                )
            )
        }
        var expected = emptyList<String>()
        composeRule.setContent {
            expected = listOf(
                stringResource(R.string.stats_day_summary, 1L, 30L, 14),
                stringResource(R.string.stats_day_summary, 0L, 0L, 3)
            )
            StatsScreen(viewModel, onNavigateBack = {})
        }

        expected.forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
    }
}
