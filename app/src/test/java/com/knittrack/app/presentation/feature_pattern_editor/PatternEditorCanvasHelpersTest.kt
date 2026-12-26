package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.PatternContent
import androidx.compose.ui.graphics.Color
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.presentation.common.chart.colorOrDefault
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * `maxColumnsOf` и `colorOrDefault` — file-level хелперы Canvas.
 * Robolectric нужен для `android.graphics.Color.parseColor`.
 */
@RunWith(RobolectricTestRunner::class)
class PatternEditorCanvasHelpersTest {

    private val symbol = Symbol(
        code = "K",
        displayName = "Лицевая",
        textGlyph = "V",
        category = SymbolCategory.STANDARD
    )

    private fun operation(columnStart: Int, span: Int = 1): PatternOperation =
        PatternOperation(
            patternRowId = PatternRowId.create(1L),
            columnStart = ColumnStart.create(columnStart),
            symbol = symbol,
            columnSpanOverride = Span.create(span)
        )

    private fun pattern(rows: List<PatternRow>): Pattern = Pattern(
        id = PatternId.create(1L),
        name = PatternName.create("Схема"),
        reading = PatternReading(
            technique = Technique.KNITTING,
            direction = PatternDirection.LTR,
            isReversible = false
        ),
        content = PatternContent(
            legend = setOf(symbol),
            rows = rows
        )
    )

    private fun row(id: Long, number: Int, ops: List<PatternOperation>) =
        PatternRow(
            id = PatternRowId.create(id),
            rowNumber = RowNumber.create(number),
            operations = ops
        )

    /** Для пустой схемы холст имеет 10 колонок. */
    @Test
    fun maxColumnsOf_emptyRows_returns10() {
        assertEquals(10, maxColumnsOf(pattern(emptyList())))
    }

    /**
     * Пол ниже 10: колонка 5 + span 3 = 8, результат всё равно 10.
     * Кейс выше пола: колонка 8 + span 3 = 11.
     */
    @Test
    fun maxColumnsOf_singleOperation_returnsColumnPlusSpan() {
        val belowFloor = pattern(listOf(row(1L, 1, listOf(operation(columnStart = 5, span = 3)))))
        assertEquals(10, maxColumnsOf(belowFloor))

        val aboveFloor = pattern(listOf(row(1L, 1, listOf(operation(columnStart = 8, span = 3)))))
        assertEquals(11, maxColumnsOf(aboveFloor))
    }

    /** Без цвета берётся запасной. */
    @Test
    fun colorOrDefault_null_returnsFallback() {
        val fallback = Color.Red
        assertEquals(fallback, colorOrDefault(null, fallback))
    }

    /** Неверный HEX-цвет заменяется запасным. */
    @Test
    fun colorOrDefault_invalidHex_returnsFallback() {
        val fallback = Color.Red
        assertEquals(fallback, colorOrDefault("not-a-hex", fallback))
    }
}
