package com.knittrack.app.data.renderer

import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.model.ChartArea
import com.knittrack.app.domain.model.ChartLayout
import com.knittrack.app.domain.model.isBlackReadableOn

private const val CELL_SIZE = 32
private const val MARGIN = 24
private const val ROW_LABEL_WIDTH = 48
private const val ROW_LABEL_GAP = 8
private const val MIN_CONTENT_WIDTH = 400
private const val TITLE_SIZE = 20
private const val TITLE_LINE = 28
private const val TEXT_SIZE = 16
private const val LEGEND_LINE = 24
private const val SECTION_GAP = 16

/** Доля кегля, которую в среднем занимает буква по ширине, с запасом: шрифт на чужом устройстве неизвестен. */
private const val LETTER_WIDTH = 0.6

/** Прямоугольник на листе, в пикселях. */
internal data class SheetBox(val x: Int, val y: Int, val width: Int, val height: Int)

/** Чёрный цвет листа, `0xRRGGBB`. */
internal const val SHEET_BLACK = 0x000000

/** Белый цвет листа, `0xRRGGBB`. */
internal const val SHEET_WHITE = 0xFFFFFF

/** Цвет из схемы: `#RRGGBB` или `#AARRGGBB`. */
private val HEX_COLOR = Regex("#([0-9A-Fa-f]{2})?([0-9A-Fa-f]{6})")

/** Петля на листе: клетка цвета [fill] (`0xRRGGBB`) и глиф в середине. */
internal data class SheetCell(val box: SheetBox, val fill: Int, val glyph: String) {

    /** Цвет глифа: тот, что виден на [fill]. */
    val glyphColor: Int = if (isBlackReadableOn(fill)) SHEET_BLACK else SHEET_WHITE
}

/** К какому краю текста относится его координата `x`. */
internal enum class SheetAlign { START, END }

/** Строка текста; [centerY] — середина строки по высоте. */
internal data class SheetText(
    val text: String,
    val x: Int,
    val centerY: Int,
    val size: Int = TEXT_SIZE,
    val align: SheetAlign = SheetAlign.START
)

/**
 * Лист экспорта, общий для SVG и PDF: название, сетка с номерами рядов и легенда.
 * Номер ряда стоит с той стороны, откуда ряд читают, стрелка показывает направление.
 *
 * @param pattern Схема хотя бы с одним рядом.
 * @param notes Пояснения под легендой, как читать схему.
 * @param nameOf Название символа для легенды.
 */
internal class ChartSheet(
    private val pattern: Pattern,
    notes: List<String>,
    private val nameOf: (Symbol) -> String
) {

    private val layout = ChartLayout(pattern.content)
    private val gridX = MARGIN + ROW_LABEL_WIDTH
    private val gridRight = gridX + pattern.content.columnCount * CELL_SIZE

    /** Ширина листа. */
    val width: Int = maxOf(gridRight + ROW_LABEL_WIDTH, MARGIN + MIN_CONTENT_WIDTH) + MARGIN

    private val title = textBlock(listOf(pattern.name.value), MARGIN, TITLE_SIZE, TITLE_LINE)
    private val gridY = MARGIN + title.size * TITLE_LINE + SECTION_GAP
    private val legend = textBlock(
        paragraphs = usedSymbols().map { "${it.textGlyph} — ${nameOf(it)}" } + notes,
        top = gridY + layout.height * CELL_SIZE + SECTION_GAP,
        size = TEXT_SIZE,
        lineHeight = LEGEND_LINE
    )

    /** Высота листа. */
    val height: Int =
        gridY + layout.height * CELL_SIZE + SECTION_GAP + legend.size * LEGEND_LINE + MARGIN

    /** Петли в порядке отрисовки. */
    val cells: List<SheetCell> = layout.operations().map { (operation, area) ->
        SheetCell(area.toBox(), operation.colorHex.toRgb(), operation.symbol.textGlyph)
    }

    /** Название, номера рядов, легенда и пояснения. */
    val texts: List<SheetText> = title + rowLabels() + legend

    private fun usedSymbols(): List<Symbol> =
        pattern.content.rows.flatMap { it.operations }.map { it.symbol }.distinctBy { it.code }

    private fun rowLabels(): List<SheetText> = pattern.content.rows.mapIndexed { index, row ->
        val centerY = gridY + layout.topOf(index) * CELL_SIZE + CELL_SIZE / 2
        if (pattern.getDirectionForRow(row) == PatternDirection.LTR) {
            SheetText("${row.rowNumber.value} →", gridX - ROW_LABEL_GAP, centerY, align = SheetAlign.END)
        } else {
            SheetText("← ${row.rowNumber.value}", gridRight + ROW_LABEL_GAP, centerY)
        }
    }

    private fun textBlock(paragraphs: List<String>, top: Int, size: Int, lineHeight: Int): List<SheetText> {
        val lettersPerLine = ((width - 2 * MARGIN) / (size * LETTER_WIDTH)).toInt()
        return paragraphs.flatMap { it.wrap(lettersPerLine) }.mapIndexed { index, line ->
            SheetText(line, MARGIN, top + index * lineHeight + lineHeight / 2, size)
        }
    }

    private fun ChartArea.toBox() = SheetBox(
        x = gridX + column * CELL_SIZE,
        y = gridY + top * CELL_SIZE,
        width = columns * CELL_SIZE,
        height = rows * CELL_SIZE
    )
}

/** Прозрачность отбрасывается; без цвета или с неверной записью петля белая. */
private fun String?.toRgb(): Int =
    this?.let(HEX_COLOR::matchEntire)?.let { it.groupValues.last().toInt(radix = 16) } ?: SHEET_WHITE

/** Переносит текст по словам; слово длиннее строки режется. */
private fun String.wrap(limit: Int): List<String> =
    split(' ').flatMap { it.chunked(limit) }.fold(emptyList()) { lines, word ->
        val last = lines.lastOrNull()
        if (last != null && last.length + 1 + word.length <= limit) {
            lines.dropLast(1) + "$last $word"
        } else {
            lines + word
        }
    }
