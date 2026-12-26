package com.knittrack.app.data.renderer

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.localization.systemSymbolNameRes
import com.knittrack.app.data.local.STARTER_PATTERNS
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import com.knittrack.app.domain.entity.Technique
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Названия символов в легенде листа. */
// Приложение пустое: настоящее в фоне меняет язык.
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "en")
class ChartSheetFactoryTest {

    private val system =
        Symbol(code = "K", displayName = "Лицевая", textGlyph = "V", category = SymbolCategory.STANDARD)
    private val factory = ChartSheetFactory(ApplicationProvider.getApplicationContext())

    private fun textsOf(symbol: Symbol, direction: PatternDirection = PatternDirection.LTR): List<String> {
        val rowId = PatternRowId.create(1L)
        val row = PatternRow(rowId, RowNumber.ONE, listOf(PatternOperation(rowId, ColumnStart.create(0), symbol)))
        val pattern = Pattern(
            id = PatternId.create(1L),
            name = PatternName.create("Test"),
            reading = PatternReading(Technique.KNITTING, direction, isReversible = false),
            content = PatternContent(rows = listOf(row))
        )
        return (factory.create(pattern) as Result.Success).data.texts.map { it.text }
    }

    /** Системный символ назван на языке приложения, свой — как назвал пользователь. */
    @Test
    fun legendNamesFollowOwner() {
        val custom = system.copy(
            ownerPatternId = PatternId.create(1L),
            displayName = "Моя петля",
            category = SymbolCategory.CUSTOM
        )

        assertTrue("V — Knit" in textsOf(system))
        assertTrue("V — Моя петля" in textsOf(custom))
    }

    /** Что делать в изнаночных рядах, сказано только там, где они есть. */
    @Test
    fun wrongSideRowsAreExplained() {
        val explained = { texts: List<String> -> texts.any { "wrong side" in it } }

        assertTrue(explained(textsOf(system, PatternDirection.ALTERNATING)))
        assertFalse(explained(textsOf(system, PatternDirection.RTL)))
    }

    /** У каждого символа готовых схем есть перевод. */
    @Test
    fun starterSymbolsAreTranslated() {
        val codes = STARTER_PATTERNS.flatMap { it.rows.flatten() }.map { it.code }.toSet()

        assertEquals(emptyList<String>(), codes.filter { systemSymbolNameRes(it) == null })
    }
}
