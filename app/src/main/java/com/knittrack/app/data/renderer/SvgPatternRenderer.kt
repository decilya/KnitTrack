package com.knittrack.app.data.renderer

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.repository.PatternImageExporter
import javax.inject.Inject

private const val WHITE = "#FFFFFF"
private const val RGB_LENGTH = 6
private val ANDROID_COLOR = Regex("#([0-9A-Fa-f]{2})?[0-9A-Fa-f]{6}")

/** Рисует схему в SVG. Символы и цвета приходят от пользователя, поэтому экранируются. */
class SvgPatternRenderer @Inject constructor() : PatternImageExporter {

    override fun exportToSvg(pattern: Pattern): Result<String> {
        if (pattern.content.rows.isEmpty()) {
            return Result.Error(AppError.ValidationError(ErrorCode.SCHEMA_EMPTY, "Схема пуста"))
        }
        val sheet = ChartSheet(pattern.content)
        return Result.Success(
            buildString {
                appendHeader(sheet)
                sheet.forEachOperation { operation, box ->
                    appendCell(box, operation.colorHex.toSvgColor(), operation.symbol.textGlyph.escapeXml())
                }
                append("</svg>\n")
            }
        )
    }

    private fun StringBuilder.appendHeader(sheet: ChartSheet) {
        val (width, height) = sheet.width to sheet.height
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"$width\" height=\"$height\" viewBox=\"0 0 $width $height\">\n")
        append("  <rect width=\"100%\" height=\"100%\" fill=\"$WHITE\" />\n")
    }

    private fun StringBuilder.appendCell(box: OperationBox, color: String, glyph: String) {
        append("  <rect x=\"${box.x}\" y=\"${box.y}\" width=\"${box.width}\" height=\"${box.height}\"")
        append(" fill=\"$color\" stroke=\"#000000\" stroke-width=\"1\" />\n")
        append("  <text x=\"${box.x + box.width / 2}\" y=\"${box.y + box.height / 2}\" font-family=\"Arial\" font-size=\"16\"")
        append(" fill=\"#000000\" text-anchor=\"middle\" dominant-baseline=\"central\">$glyph</text>\n")
    }

    /** Прозрачность `#AARRGGBB` отбрасывается: в SVG восьмизначная запись — `#RRGGBBAA`. */
    private fun String?.toSvgColor(): String =
        this?.takeIf(ANDROID_COLOR::matches)?.let { "#" + it.takeLast(RGB_LENGTH) } ?: WHITE

    private fun String.escapeXml(): String =
        replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
