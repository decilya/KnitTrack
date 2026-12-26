package com.knittrack.app.data.renderer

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
import org.junit.Assert.assertTrue
import org.junit.Test

/** Лист экспорта: по нему вяжут без приложения. */
class ChartSheetTest {

    private val knit = symbol("K", "V")
    private val purl = symbol("P", "-")

    private fun symbol(code: String, glyph: String) =
        Symbol(code = code, displayName = code, textGlyph = glyph, category = SymbolCategory.STANDARD)

    private fun row(number: Int, vararg symbols: Symbol): PatternRow {
        val id = PatternRowId.create(number.toLong())
        return PatternRow(
            id,
            RowNumber.create(number),
            symbols.mapIndexed { column, symbol -> PatternOperation(id, ColumnStart.create(column), symbol) }
        )
    }

    private fun sheet(vararg rows: PatternRow, name: String = "Рис") = ChartSheet(
        Pattern(
            id = PatternId.create(1L),
            name = PatternName.create(name),
            reading = PatternReading(Technique.KNITTING, PatternDirection.ALTERNATING, isReversible = false),
            content = PatternContent(legend = setOf(knit, purl, symbol("O", "o")), rows = rows.toList())
        ),
        notes = listOf("Читать снизу")
    ) { "имя ${it.code}" }

    /** Второй ряд нарисован прямо над первым. */
    @Test
    fun rowsGoFromBottomToTop() {
        val (first, second) = sheet(row(1, knit), row(2, purl)).cells

        assertEquals(first.box.y, second.box.y + second.box.height)
    }

    /** Лицевой ряд подписан справа, изнаночный слева, номер стоит напротив своего ряда. */
    @Test
    fun rowNumberStandsWhereReadingStarts() {
        val sheet = sheet(row(1, knit), row(2, purl))
        val first = sheet.texts.single { it.text == "← 1" }
        val second = sheet.texts.single { it.text == "2 →" }

        assertTrue(first.x > sheet.cells[0].box.x + sheet.cells[0].box.width)
        assertTrue(second.x < sheet.cells[1].box.x && second.align == SheetAlign.END)
        assertEquals(sheet.cells.map { it.box.y + it.box.height / 2 }, listOf(first.centerY, second.centerY))
    }

    /** Название первой строкой, под сеткой символы из рядов и пояснение. */
    @Test
    fun titleAndLegendFrameTheGrid() {
        val sheet = sheet(row(1, knit, purl, knit))

        assertEquals("Рис", sheet.texts.first().text)
        assertEquals(listOf("V — имя K", "- — имя P", "Читать снизу"), sheet.texts.takeLast(3).map { it.text })
        assertTrue(sheet.texts.last().centerY < sheet.height)
    }

    /** Длинное название переносится целиком и не наезжает на сетку. */
    @Test
    fun longTitleIsWrapped() {
        val name = "Очень длинное название ".repeat(4).trim()
        val sheet = sheet(row(1, knit), name = name)
        val title = sheet.texts.filter { it.size > sheet.texts.last().size }

        assertTrue(title.size > 1)
        assertEquals(name, title.joinToString(" ") { it.text })
        assertTrue(title.last().centerY + title.last().size / 2 < sheet.cells.single().box.y)
    }
}
