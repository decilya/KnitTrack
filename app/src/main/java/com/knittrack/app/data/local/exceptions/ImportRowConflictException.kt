package com.knittrack.app.data.local.exceptions

/**
 * Позиция ряда в схеме при импорте уже занята другим рядом.
 *
 * Бросает [com.knittrack.app.data.repository.PatternImportWriter.saveRows], когда ряд из бэкапа
 * претендует на `(pattern_id, row_number)`, который локально держит ряд с другим id
 * (например, после D&D-reorder). Импорт откатывается целиком; импортёр
 * превращает исключение в `ErrorCode.IMPORT_ROW_CONFLICT`.
 */
class ImportRowConflictException(patternId: Long, rowNumber: Int) :
    Exception("Позиция ряда занята: patternId=$patternId, rowNumber=$rowNumber")
