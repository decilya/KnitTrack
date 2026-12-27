package com.knittrack.app.data.mapper

import com.knittrack.app.data.dto.PatternOperationDto
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Маппинг операции в DTO бэкапа и обратно. */
class PatternOperationDtoMappersTest {

    /** Операция без высоты даёт null, высота из файла бэкапа сохраняется. */
    @Test
    fun operation_domainDropsRowSpan_dtoKeepsIt() {
        val symbol = Symbol(
            code = "K",
            displayName = "Лицевая",
            textGlyph = "V",
            category = SymbolCategory.STANDARD
        )
        val operation = PatternOperation(
            patternRowId = PatternRowId.create(10L),
            columnStart = ColumnStart.create(0),
            symbol = symbol,
            repeatCode = "A"
        )
        val fromDomain = operation.toDto()
        assertEquals("K", fromDomain.symbolCode)
        assertNull(fromDomain.rowSpanOverride)
        assertEquals("A", fromDomain.toDomain().repeatCode)

        val fromFile = PatternOperationDto(
            patternRowId = 10L,
            columnStart = 0,
            symbolCode = "K",
            rowSpanOverride = 2
        )
        assertEquals(2, fromFile.toDomain().rowSpanOverride?.value)
    }
}
