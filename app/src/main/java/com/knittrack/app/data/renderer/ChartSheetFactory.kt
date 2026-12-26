package com.knittrack.app.data.renderer

import android.content.Context
import com.knittrack.app.R
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.localization.systemSymbolNameRes
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.Technique
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Собирает лист экспорта с легендой на языке приложения. */
class ChartSheetFactory @Inject constructor(@param:ApplicationContext private val context: Context) {

    /** Лист для схемы или ошибка [ErrorCode.SCHEMA_EMPTY], если в ней нет рядов. */
    internal fun create(pattern: Pattern): Result<ChartSheet> =
        if (pattern.content.rows.isEmpty()) {
            Result.Error(AppError.ValidationError(ErrorCode.SCHEMA_EMPTY, "Схема пуста"))
        } else {
            Result.Success(ChartSheet(pattern, notesFor(pattern.reading).map(context::getString), ::nameOf))
        }

    /** Схема с чередованием рядов нарисована с лицевой стороны, это надо пояснить для изнаночных рядов. */
    private fun notesFor(reading: PatternReading): List<Int> = listOfNotNull(
        R.string.chart_note_order,
        R.string.chart_note_wrong_side.takeIf {
            reading.technique == Technique.KNITTING && reading.direction == PatternDirection.ALTERNATING
        }
    )

    private fun nameOf(symbol: Symbol): String =
        systemSymbolNameRes(symbol.code)?.takeIf { symbol.ownerPatternId == null }?.let(context::getString)
            ?: symbol.displayName
}
