package com.knittrack.app.data.mapper

import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Маппинг символа в DTO бэкапа и обратно. */
class SymbolDtoMappersTest {

    /** Код и размеры символа сохраняются. */
    @Test
    fun symbol_roundTripKeepsCodeAndSpans() {
        val symbol = Symbol(
            code = "K",
            displayName = "Лицевая",
            textGlyph = "V",
            category = SymbolCategory.STANDARD,
            defaultColumnSpan = Span.create(2),
            defaultRowSpan = Span.create(1)
        )
        val dto = symbol.toDto()
        val restored = dto.toDomain()
        assertEquals("K", restored.code)
        assertNull(restored.ownerPatternId)
        assertEquals(2, restored.defaultColumnSpan.value)
        assertEquals("K", dto.toEntity().code)
        assertEquals(2, dto.toEntity().defaultColumnSpan)
    }
}
