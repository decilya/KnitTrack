package com.knittrack.app.data.renderer

import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.repository.PatternImageExporter
import java.util.Locale
import javax.inject.Inject

/** Рисует схему в SVG. Тексты и цвета приходят от пользователя, поэтому экранируются. */
class SvgPatternRenderer @Inject constructor(private val sheets: ChartSheetFactory) : PatternImageExporter {

    override fun exportToSvg(pattern: Pattern): Result<String> = sheets.create(pattern).map { sheet ->
        buildString {
            appendHeader(sheet)
            sheet.cells.forEach { appendCell(it) }
            sheet.texts.forEach { appendText(it) }
            append("</svg>\n")
        }
    }

    private fun StringBuilder.appendHeader(sheet: ChartSheet) {
        val (width, height) = sheet.width to sheet.height
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"$width\" height=\"$height\" viewBox=\"0 0 $width $height\">\n")
        append("  <rect width=\"100%\" height=\"100%\" fill=\"${SHEET_WHITE.toSvgColor()}\" />\n")
    }

    private fun StringBuilder.appendCell(cell: SheetCell) {
        val box = cell.box
        append("  <rect x=\"${box.x}\" y=\"${box.y}\" width=\"${box.width}\" height=\"${box.height}\"")
        append(" fill=\"${cell.fill.toSvgColor()}\" stroke=\"#000000\" stroke-width=\"1\" />\n")
        append("  <text x=\"${box.x + box.width / 2}\" y=\"${box.y + box.height / 2}\" font-family=\"Arial\" font-size=\"16\"")
        append(" fill=\"${cell.glyphColor.toSvgColor()}\" text-anchor=\"middle\" dominant-baseline=\"central\">${cell.glyph.escapeXml()}</text>\n")
    }

    private fun StringBuilder.appendText(line: SheetText) {
        val anchor = when (line.align) {
            SheetAlign.START -> "start"
            SheetAlign.END -> "end"
        }
        append("  <text x=\"${line.x}\" y=\"${line.centerY}\" font-family=\"Arial\" font-size=\"${line.size}\"")
        append(" fill=\"#000000\" text-anchor=\"$anchor\" dominant-baseline=\"central\">${line.text.escapeXml()}</text>\n")
    }

    private fun Int.toSvgColor(): String = "#%06X".format(Locale.ROOT, this)

    /** Управляющие символы в XML запрещены и выбрасываются. */
    private fun String.escapeXml(): String =
        filterNot(Char::isISOControl).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
