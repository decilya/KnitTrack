package com.knittrack.app.data.renderer

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.repository.PdfPatternExporter
import java.io.IOException
import java.io.OutputStream
import javax.inject.Inject
import timber.log.Timber

private const val GLYPH_SIZE = 16f

/** Насколько базовая линия ниже середины строки, в долях кегля. */
private const val BASELINE_SHIFT = 0.36f

/** Рисует схему на одном листе PDF средствами Android [PdfDocument]. */
class PdfPatternRenderer @Inject constructor(private val sheets: ChartSheetFactory) : PdfPatternExporter {

    override fun exportToPdf(pattern: Pattern, outputStream: OutputStream): Result<Unit> =
        sheets.create(pattern).flatMap { write(it, pattern, outputStream) }

    private fun write(sheet: ChartSheet, pattern: Pattern, outputStream: OutputStream): Result<Unit> {
        val document = PdfDocument()
        return try {
            document.drawSheet(sheet)
            document.writeTo(outputStream)
            Result.Success(Unit)
        } catch (e: IOException) {
            Timber.e(e, "exportToPdf id=%d failed", pattern.id.value)
            Result.Error(AppError.IoError(e))
        } finally {
            document.close()
        }
    }

    private fun PdfDocument.drawSheet(sheet: ChartSheet) {
        val page = startPage(PdfDocument.PageInfo.Builder(sheet.width, sheet.height, 1).create())
        val paint = Paint()
        page.canvas.drawColor(Color.WHITE)
        sheet.cells.forEach { page.canvas.drawCell(paint, it) }
        sheet.texts.forEach { page.canvas.drawLine(paint, it) }
        finishPage(page)
    }

    private fun Canvas.drawCell(paint: Paint, sheetCell: SheetCell) {
        val box = sheetCell.box
        val cell = RectF(
            box.x.toFloat(), box.y.toFloat(), (box.x + box.width).toFloat(), (box.y + box.height).toFloat()
        )
        paint.style = Paint.Style.FILL
        paint.color = sheetCell.colorHex.toPdfColor()
        drawRect(cell, paint)

        paint.style = Paint.Style.STROKE
        paint.color = Color.BLACK
        paint.strokeWidth = 1f
        drawRect(cell, paint)

        paint.style = Paint.Style.FILL
        paint.textSize = GLYPH_SIZE
        paint.textAlign = Paint.Align.CENTER
        drawText(sheetCell.glyph, cell.centerX(), cell.centerY() + GLYPH_SIZE * BASELINE_SHIFT, paint)
    }

    private fun Canvas.drawLine(paint: Paint, line: SheetText) {
        paint.color = Color.BLACK
        paint.textSize = line.size.toFloat()
        paint.textAlign = when (line.align) {
            SheetAlign.START -> Paint.Align.LEFT
            SheetAlign.END -> Paint.Align.RIGHT
        }
        drawText(line.text, line.x.toFloat(), line.centerY + line.size * BASELINE_SHIFT, paint)
    }

    private fun String?.toPdfColor(): Int = try {
        this?.let(Color::parseColor) ?: Color.WHITE
    } catch (e: IllegalArgumentException) {
        Timber.w(e, "Неверный цвет операции: %s", this)
        Color.WHITE
    }
}
