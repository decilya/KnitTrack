package com.knittrack.app.domain.entity

import androidx.annotation.Keep

/**
 * Символ схемы (системный или кастомный).
 *
 * Системный символ: ownerPatternId = null (глобальный справочник).
 * Кастомный символ: ownerPatternId != null (принадлежит одной схеме).
 *
 * Символ — не часть агрегата Pattern: системный не принадлежит ни одной схеме.
 * Сохраняет и удаляет символы [com.knittrack.app.domain.repository.PatternRepository].
 *
 * @property code Уникальный код символа (PK). Стабилен, не меняется при
 *   переименовании в UI.
 * @property ownerPatternId Идентификатор схемы-владельца для кастомных
 *   символов. null — системный символ.
 * @property displayName Внутреннее название для редактора схем. НЕ для UI:
 *   локализованное имя при необходимости задаётся в Presentation.
 * @property textGlyph Текстовый глиф (например, "V" для лицевой).
 * @property category Категория (STANDARD или CUSTOM).
 * @property defaultColumnSpan Ширина символа по умолчанию в колонках.
 * @property defaultRowSpan Высота символа по умолчанию в рядах.
 */
@Keep
data class Symbol(
    val code: String,
    val ownerPatternId: PatternId? = null,
    val displayName: String,
    val textGlyph: String,
    val category: SymbolCategory,
    val defaultColumnSpan: Span = Span.ONE,
    val defaultRowSpan: Span = Span.ONE
) {
    init {
        require(code.isNotBlank()) { "Код символа не может быть пустым" }
        require(displayName.isNotBlank()) { "Название символа не может быть пустым" }
        require(textGlyph.isNotEmpty()) { "Глиф символа не может быть пустым" }
    }
}
