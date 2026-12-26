package com.knittrack.app.data.renderer

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.repository.PdfPatternExporter
import java.io.IOException
import java.io.OutputStream
import javax.inject.Inject
import timber.log.Timber

private const val GLYPH_SIZE = 16f
private const val GLYPH_BASELINE_SHIFT = 6f

/** Рисует схему на одном листе PDF средствами Android [PdfDocument]. */
class PdfPatternRenderer @Inject constructor() : PdfPatternExporter {

    override fun exportToPdf(pattern: Pattern, outputStream: OutputStream): Result<Unit> {
        if (pattern.content.rows.isEmpty()) {
            return Result.Error(AppError.ValidationError(ErrorCode.SCHEMA_EMPTY, "Схема пуста"))
        }
        val document = PdfDocument()
        return try {
            document.drawSheet(ChartSheet(pattern.content))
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
        sheet.forEachOperation { operation, box -> page.canvas.drawCell(paint, operation, box) }
        finishPage(page)
    }

    private fun Canvas.drawCell(paint: Paint, operation: PatternOperation, box: OperationBox) {
        val cell = RectF(
            box.x.toFloat(), box.y.toFloat(), (box.x + box.width).toFloat(), (box.y + box.height).toFloat()
        )
        paint.style = Paint.Style.FILL
        paint.color = operation.colorHex.toPdfColor()
        drawRect(cell, paint)

        paint.style = Paint.Style.STROKE
        paint.color = Color.BLACK
        paint.strokeWidth = 1f
        drawRect(cell, paint)

        paint.style = Paint.Style.FILL
        paint.textSize = GLYPH_SIZE
        paint.textAlign = Paint.Align.CENTER
        drawText(operation.symbol.textGlyph, cell.centerX(), cell.centerY() + GLYPH_BASELINE_SHIFT, paint)
    }

    private fun String?.toPdfColor(): Int = try {
        this?.let(Color::parseColor) ?: Color.WHITE
    } catch (e: IllegalArgumentException) {
        Timber.w(e, "Неверный цвет операции: %s", this)
        Color.WHITE
    }
}
