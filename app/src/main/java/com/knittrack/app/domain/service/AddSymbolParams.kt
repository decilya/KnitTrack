package com.knittrack.app.domain.service

import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.Span

/**
 * Параметры добавления кастомного символа в схему.
 */
data class AddSymbolParams(
    val patternId: PatternId,
    val code: String,
    val displayName: String,
    val textGlyph: String,
    val defaultColumnSpan: Span = Span.ONE
)
