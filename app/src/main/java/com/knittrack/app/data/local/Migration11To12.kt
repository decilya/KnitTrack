package com.knittrack.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Символы кос, ажура и крючка: без них готовые схемы не записать. */
internal const val CHART_SYMBOLS_INSERT = """
    INSERT OR IGNORE INTO symbols
    (code, owner_pattern_id, display_name, text_glyph, category, default_column_span, default_row_span)
    VALUES
    ('CDD', NULL, 'Три вместе, средняя сверху', 'Λ', 'STANDARD', 1, 1),
    ('C4F', NULL, 'Коса 2×2 с наклоном влево', '2\2', 'STANDARD', 4, 1),
    ('C4B', NULL, 'Коса 2×2 с наклоном вправо', '2/2', 'STANDARD', 4, 1),
    ('C6F', NULL, 'Коса 3×3 с наклоном влево', '3\3', 'STANDARD', 6, 1),
    ('C6B', NULL, 'Коса 3×3 с наклоном вправо', '3/3', 'STANDARD', 6, 1),
    ('CH', NULL, 'Воздушная петля', '○', 'STANDARD', 1, 1),
    ('SC', NULL, 'Столбик без накида', '×', 'STANDARD', 1, 1),
    ('DC', NULL, 'Столбик с накидом', '†', 'STANDARD', 1, 1)
"""

/** Миграция 11→12: новые символы и готовые схемы. Таблицы не меняются. */
internal class Migration11To12(private val starterPatterns: StarterPatternSeeder) : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(CHART_SYMBOLS_INSERT)
        starterPatterns.seed(db)
    }
}
