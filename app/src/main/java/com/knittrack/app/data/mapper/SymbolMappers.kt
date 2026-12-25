package com.knittrack.app.data.mapper

import com.knittrack.app.data.local.entity.PatternRepeatEntity
import com.knittrack.app.data.local.entity.SymbolEntity
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternRepeat
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.entity.StitchCount
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory

/**
 * Маппер [SymbolEntity] (Data слой) в [Symbol] (Domain слой).
 *
 * Категория и span восстанавливаются безопасно с fallback:
 * неизвестная категория → [SymbolCategory.STANDARD], невалидный span → [Span.ONE].
 * Это защищает от повреждённых данных в БД и не падает на устаревших бэкапах.
 *
 * `ownerPatternId` — `PatternId?` (P2-1, 02.11.2026): системные символы
 * имеют `null`, кастомные — VO-идентификатор схемы-владельца.
 */
fun Symbol.toEntity(): SymbolEntity = SymbolEntity(
    code = code,
    ownerPatternId = ownerPatternId?.value,
    displayName = displayName,
    textGlyph = textGlyph,
    category = category.name,
    defaultColumnSpan = defaultColumnSpan.value,
    defaultRowSpan = defaultRowSpan.value
)

/** Преобразует Room Entity в доменный объект. */
fun SymbolEntity.toDomain(): Symbol = Symbol(
    code = code,
    ownerPatternId = ownerPatternId?.let { PatternId.createOrNull(it) },
    displayName = displayName,
    textGlyph = textGlyph,
    category = SymbolCategory.fromNameOrDefault(category),
    defaultColumnSpan = Span.createOrDefault(defaultColumnSpan),
    defaultRowSpan = Span.createOrDefault(defaultRowSpan)
)

/**
 * Маппер [PatternRepeatEntity] (Data слой) в [PatternRepeat] (Domain слой).
 *
 * Инварианты `stitchCount > 0` и `rowCount > 0` защищены в [PatternRepeat.init];
 * при повреждённых данных с нулевыми значениями маппинг бросит
 * IllegalArgumentException — это P2 в TECHDEBT (нужен CHECK в БД, миграция v6).
 */
fun PatternRepeat.toEntity(patternId: Long): PatternRepeatEntity = PatternRepeatEntity(
    patternId = patternId,
    code = code,
    stitchCount = stitchCount.value,
    rowCount = rowCount.value
)

/** Преобразует Room Entity в доменный объект. */
fun PatternRepeatEntity.toDomain(): PatternRepeat = PatternRepeat(
    code = code,
    stitchCount = StitchCount.createOrDefault(stitchCount),
    rowCount = RowCount.createOrDefault(rowCount)
)
