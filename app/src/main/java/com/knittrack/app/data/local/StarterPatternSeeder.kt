package com.knittrack.app.data.local

import android.database.sqlite.SQLiteDatabase
import androidx.core.content.contentValuesOf
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.knittrack.app.domain.entity.PatternDirection

/**
 * Кладёт в базу готовые схемы: при установке и один раз при обновлении.
 * Удалённая или изменённая пользователем схема сама не возвращается.
 *
 * @param nameOf Название по id строкового ресурса на языке приложения.
 */
internal class StarterPatternSeeder(private val nameOf: (Int) -> String) : RoomDatabase.Callback() {

    override fun onCreate(db: SupportSQLiteDatabase) = seed(db)

    /**
     * Добавляет схемы. Код символа уникален на всю базу: если пользователь уже
     * занял его своим символом, схема с этим кодом пропускается, иначе она бы не открылась.
     */
    fun seed(db: SupportSQLiteDatabase) {
        val spans = systemSymbolSpans(db)
        STARTER_PATTERNS
            .filter { pattern -> pattern.rows.flatten().all { it.code in spans } }
            .forEach { insertPattern(db, it, spans) }
    }

    private fun systemSymbolSpans(db: SupportSQLiteDatabase): Map<String, Int> =
        db.query("SELECT code, default_column_span FROM symbols WHERE owner_pattern_id IS NULL").use { cursor ->
            buildMap { while (cursor.moveToNext()) put(cursor.getString(0), cursor.getInt(1)) }
        }

    private fun insertPattern(db: SupportSQLiteDatabase, pattern: StarterPattern, spans: Map<String, Int>) {
        val patternId = db.insert(
            "patterns",
            SQLiteDatabase.CONFLICT_IGNORE,
            contentValuesOf(
                "name" to nameOf(pattern.nameRes),
                "technique" to pattern.technique.name,
                "direction" to PatternDirection.ALTERNATING.name,
                "is_reversible" to false,
                "image_offset_x" to 0f,
                "image_offset_y" to 0f,
                "image_scale" to 1f,
                "uuid" to pattern.uuid
            )
        )
        if (patternId == ALREADY_THERE) return
        pattern.rows.forEachIndexed { index, stitches ->
            val rowId = db.insert(
                "pattern_rows",
                SQLiteDatabase.CONFLICT_ABORT,
                contentValuesOf("pattern_id" to patternId, "row_number" to index + 1)
            )
            insertStitches(db, rowId, stitches, spans)
        }
    }

    private fun insertStitches(
        db: SupportSQLiteDatabase,
        rowId: Long,
        stitches: List<StarterStitch>,
        spans: Map<String, Int>
    ) {
        var column = 0
        stitches.forEach { stitch ->
            db.insert(
                "pattern_operations",
                SQLiteDatabase.CONFLICT_ABORT,
                contentValuesOf(
                    "pattern_row_id" to rowId,
                    "column_start" to column,
                    "symbol_code" to stitch.code,
                    "color_hex" to stitch.colorHex
                )
            )
            column += spans.getValue(stitch.code)
        }
    }

    private companion object {
        /** Что возвращает вставка, если схема с таким uuid уже есть. */
        const val ALREADY_THERE = -1L
    }
}
