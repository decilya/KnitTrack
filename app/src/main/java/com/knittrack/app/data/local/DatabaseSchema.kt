package com.knittrack.app.data.local

/** Величина карточки: null или в тех же границах, что в Domain. */
private fun amount(column: String, nullable: Boolean = true): String =
    "$column REAL${if (nullable) "" else " NOT NULL"} CHECK($column BETWEEN 0.1 AND 1000)"

/**
 * Таблицы с `CHECK`: Room таких правил не описывает, поэтому при установке создаёт их без проверок.
 * Порядок важен: сначала те, на которые ссылаются. Колонки, ключи и индексы повторяют сущности.
 */
internal val CHECKED_TABLES: Map<String, String> = mapOf(
    "projects" to """
        CREATE TABLE projects (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            name TEXT NOT NULL CHECK(length(trim(name)) > 0 AND length(name) <= 100),
            category TEXT NOT NULL,
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL,
            total_time_seconds INTEGER NOT NULL CHECK(total_time_seconds >= 0),
            total_rows INTEGER NOT NULL DEFAULT 0 CHECK(total_rows >= 0),
            target_row_count INTEGER,
            pattern_id INTEGER,
            current_pattern_row_id INTEGER,
            current_stitch INTEGER NOT NULL DEFAULT 0,
            sync_status TEXT NOT NULL,
            uuid TEXT NOT NULL DEFAULT '',
            row_correction INTEGER NOT NULL DEFAULT 0,
            repeat_rows INTEGER CHECK(repeat_rows BETWEEN 1 AND 1000),
            FOREIGN KEY(pattern_id) REFERENCES patterns(id) ON DELETE SET NULL,
            FOREIGN KEY(current_pattern_row_id) REFERENCES pattern_rows(id) ON DELETE SET NULL
        )
    """,
    "sessions" to """
        CREATE TABLE sessions (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            project_id INTEGER NOT NULL,
            start_time INTEGER NOT NULL,
            end_time INTEGER NOT NULL,
            duration_seconds INTEGER NOT NULL CHECK(duration_seconds >= 0),
            row_count INTEGER NOT NULL,
            updated_at INTEGER NOT NULL,
            sync_status TEXT NOT NULL,
            uuid TEXT NOT NULL DEFAULT '',
            FOREIGN KEY(project_id) REFERENCES projects(id) ON DELETE CASCADE
        )
    """,
    "pattern_repeats" to """
        CREATE TABLE pattern_repeats (
            pattern_id INTEGER NOT NULL,
            code TEXT NOT NULL,
            stitch_count INTEGER NOT NULL CHECK(stitch_count > 0),
            row_count INTEGER NOT NULL CHECK(row_count > 0),
            PRIMARY KEY(pattern_id, code),
            FOREIGN KEY(pattern_id) REFERENCES patterns(id) ON DELETE CASCADE
        )
    """,
    "craft_cards" to """
        CREATE TABLE craft_cards (
            project_id INTEGER NOT NULL,
            recipient TEXT, size TEXT, remarks TEXT, material TEXT, thickness TEXT, colors TEXT, tool TEXT,
            ${amount("swatch_side", nullable = false)},
            ${amount("stitches_before")},
            ${amount("rows_before")},
            ${amount("stitches_after")},
            ${amount("rows_after")},
            stretch_percent REAL NOT NULL CHECK(stretch_percent BETWEEN -50 AND 50),
            stitch_multiple INTEGER NOT NULL CHECK(stitch_multiple BETWEEN 1 AND 100),
            heel TEXT,
            PRIMARY KEY(project_id),
            FOREIGN KEY(project_id) REFERENCES projects(id) ON DELETE CASCADE
        )
    """,
    "card_measurements" to """
        CREATE TABLE card_measurements (
            project_id INTEGER NOT NULL,
            position INTEGER NOT NULL,
            name TEXT NOT NULL,
            axis TEXT NOT NULL,
            ${amount("centimeters")},
            PRIMARY KEY(project_id, position),
            FOREIGN KEY(project_id) REFERENCES craft_cards(project_id) ON DELETE CASCADE
        )
    """
)

/** Индексы [CHECKED_TABLES]: исчезают вместе с таблицей Room, поэтому создаются снова. */
internal val CHECKED_TABLE_INDICES: List<String> = listOf(
    "CREATE INDEX index_projects_pattern_id ON projects (pattern_id)",
    "CREATE INDEX index_projects_current_pattern_row_id ON projects (current_pattern_row_id)",
    "CREATE UNIQUE INDEX index_projects_uuid ON projects (uuid)",
    "CREATE INDEX index_sessions_project_id ON sessions (project_id)",
    "CREATE INDEX index_sessions_start_time ON sessions (start_time)",
    "CREATE UNIQUE INDEX index_sessions_uuid ON sessions (uuid)"
)

/** Прогресс проекта стоит на ряде его же схемы, а петли без ряда не бывает. */
private const val PROGRESS_CHECK = """
    BEGIN
        SELECT RAISE(ABORT, 'Ряд не принадлежит схеме проекта')
        WHERE NEW.current_pattern_row_id IS NOT NULL AND NOT EXISTS (
            SELECT 1 FROM pattern_rows WHERE id = NEW.current_pattern_row_id AND pattern_id IS NEW.pattern_id
        );
        SELECT RAISE(ABORT, 'Петли без ряда невозможны')
        WHERE NEW.current_stitch > 0 AND NEW.current_pattern_row_id IS NULL;
    END
"""

/** Раппорт операции описан в той же схеме. `repeat_code` не внешний ключ, поэтому следит триггер. */
private const val REPEAT_CHECK = """
    BEGIN
        SELECT RAISE(ABORT, 'Раппорт не принадлежит схеме')
        WHERE NEW.repeat_code IS NOT NULL AND NOT EXISTS (
            SELECT 1 FROM pattern_repeats pr
            INNER JOIN pattern_rows r ON r.pattern_id = pr.pattern_id
            WHERE r.id = NEW.pattern_row_id AND pr.code = NEW.repeat_code
        );
    END
"""

/** Правила между таблицами: `CHECK` видит только свою строку. */
internal val INTEGRITY_TRIGGERS: List<String> = listOf(
    "CREATE TRIGGER trg_progress_check_insert BEFORE INSERT ON projects $PROGRESS_CHECK",
    "CREATE TRIGGER trg_progress_check_update " +
        "BEFORE UPDATE OF current_pattern_row_id, current_stitch, pattern_id ON projects $PROGRESS_CHECK",
    "CREATE TRIGGER trg_repeat_code_check_insert BEFORE INSERT ON pattern_operations $REPEAT_CHECK",
    "CREATE TRIGGER trg_repeat_code_check_update BEFORE UPDATE OF repeat_code ON pattern_operations " +
        "WHEN OLD.repeat_code IS NOT NEW.repeat_code $REPEAT_CHECK"
)

/** Символы легенды, общие для всех схем: из них же составлены готовые схемы. */
internal const val SYSTEM_SYMBOLS_INSERT = """
    INSERT INTO symbols
    (code, owner_pattern_id, display_name, text_glyph, category, default_column_span, default_row_span)
    VALUES
    ('K', NULL, 'Лицевая', 'V', 'STANDARD', 1, 1),
    ('P', NULL, 'Изнаночная', '-', 'STANDARD', 1, 1),
    ('O', NULL, 'Накид', 'o', 'STANDARD', 1, 1),
    ('K2tog', NULL, 'Две вместе лицевой', '/', 'STANDARD', 1, 1),
    ('SSK', NULL, 'Две вместе с наклоном влево', '\', 'STANDARD', 1, 1),
    ('SL', NULL, 'Снять петлю', '▢', 'STANDARD', 1, 1),
    ('CDD', NULL, 'Три вместе, средняя сверху', 'Λ', 'STANDARD', 1, 1),
    ('C4F', NULL, 'Коса 2×2 с наклоном влево', '2\2', 'STANDARD', 4, 1),
    ('C4B', NULL, 'Коса 2×2 с наклоном вправо', '2/2', 'STANDARD', 4, 1),
    ('C6F', NULL, 'Коса 3×3 с наклоном влево', '3\3', 'STANDARD', 6, 1),
    ('C6B', NULL, 'Коса 3×3 с наклоном вправо', '3/3', 'STANDARD', 6, 1),
    ('CH', NULL, 'Воздушная петля', '○', 'STANDARD', 1, 1),
    ('SC', NULL, 'Столбик без накида', '×', 'STANDARD', 1, 1),
    ('DC', NULL, 'Столбик с накидом', '†', 'STANDARD', 1, 1)
"""
