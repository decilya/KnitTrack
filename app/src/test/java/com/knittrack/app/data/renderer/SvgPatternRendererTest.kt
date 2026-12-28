package com.knittrack.app.data.renderer

import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.R
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import com.knittrack.app.domain.entity.Technique
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternOperation
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты для [SvgPatternRenderer].
 *
 * Проверяют корректность генерации SVG и обработку пустой схемы.
 */
class SvgPatternRendererTest {

    private val renderer = SvgPatternRenderer(
        ChartSheetFactory(
            mockk {
                every { getString(any()) } returns "Note"
                every { getString(R.string.symbol_knit) } returns "Knit"
            }
        )
    )

    private fun createSymbol(glyph: String = "V") = Symbol(
        code = "K",
        ownerPatternId = null,
        displayName = "Лицевая",
        textGlyph = glyph,
        category = SymbolCategory.STANDARD,
        defaultColumnSpan = Span.ONE,
        defaultRowSpan = Span.ONE
    )

    private fun createPattern(withOperations: Boolean = true, glyph: String = "V", colorHex: String? = null): Pattern {
        val symbol = createSymbol(glyph)
        val operations = if (withOperations) {
            listOf(
                PatternOperation(
                    patternRowId = PatternRowId.create(1L),
                    columnStart = ColumnStart.create(0),
                    symbol = symbol,
                    colorHex = colorHex,
                    columnSpanOverride = Span.create(2),
                    rowSpanOverride = Span.create(2)
                )
            )
        } else emptyList()

        return Pattern(
            id = PatternId.create(1L),
            name = PatternName.create("Test Pattern"),
            reading = PatternReading(
                technique = Technique.KNITTING,
                direction = PatternDirection.LTR,
                isReversible = false
            ),
            content = PatternContent(
                legend = setOf(symbol),
                rows = listOf(PatternRow(id = PatternRowId.create(1L), rowNumber = RowNumber.create(1), operations = operations)),
                repeats = emptyList()
            )
        )
    }

    /**
     * Проверяет, что пустая схема возвращает [AppError.ValidationError] с кодом [ErrorCode.SCHEMA_EMPTY].
     */
    @Test
    fun exportToSvg_emptyPattern_returnsValidationError() {
        val pattern = createPattern(withOperations = false).copy(content = PatternContent())
        val result = renderer.exportToSvg(pattern)
        
        assertTrue(result is Result.Error)
        val error = (result as Result.Error).error
        assertTrue(error is AppError.ValidationError)
        assertTrue((error as AppError.ValidationError).code == ErrorCode.SCHEMA_EMPTY)
    }

    /**
     * Проверяет, что валидная схема возвращает [Result.Success] со строкой SVG,
     * содержащей клетку с глифом, название, номер ряда и легенду.
     */
    @Test
    fun exportToSvg_validPattern_returnsSvgString() {
        val pattern = createPattern()
        val result = renderer.exportToSvg(pattern)
        
        assertTrue(result is Result.Success)
        val svg = (result as Result.Success).data
        
        assertTrue(svg.contains("<svg"))
        assertTrue(svg.contains("</svg>"))
        assertTrue(svg.contains("""width="64" height="64" fill="""))
        assertTrue(svg.contains(">V</text>"))
        assertTrue(svg.contains(">Test Pattern</text>"))
        assertTrue(svg.contains(">1 →</text>"))
        assertTrue(svg.contains(">V — Knit</text>"))
    }

    /** Символ `<` и цвет из чужого бэкапа не ломают разметку. */
    @Test
    fun userTextIsEscaped() {
        val pattern = createPattern(glyph = "<&", colorHex = "red\"/><script>")

        val svg = (renderer.exportToSvg(pattern) as Result.Success).data

        assertTrue(svg.contains(">&lt;&amp;</text>"))
        assertTrue(svg.contains("""fill="#FFFFFF" stroke"""))
        assertFalse(svg.contains("script"))
    }

    /** Знак виден на петле любого цвета: на тёмной он белый, на светлой чёрный. */
    @Test
    fun glyphIsReadableOnAnyColor() {
        mapOf("#000080" to "#FFFFFF", "#FFD700" to "#000000").forEach { (stitch, glyph) ->
            val svg = (renderer.exportToSvg(createPattern(colorHex = stitch)) as Result.Success).data

            assertTrue(stitch, svg.contains("""fill="$glyph" text-anchor="middle""""))
        }
    }

    /** Цвет Android `#AARRGGBB` записывается без прозрачности: SVG читает байты в другом порядке. */
    @Test
    fun androidColorIsConverted() {
        val svg = (renderer.exportToSvg(createPattern(colorHex = "#FF112233")) as Result.Success).data

        assertTrue(svg.contains("""fill="#112233""""))
    }
}
