package com.knittrack.app.presentation.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.knittrack.app.domain.entity.Symbol

private val MIN_CHIP_WIDTH = 56.dp

/**
 * Сетка символов легенды; TalkBack читает название символа, а не значок.
 *
 * @param selectedCode Код выбранного символа; null — не выбран.
 * @param maxHeight Выше этого сетка прокручивается.
 */
@Composable
internal fun SymbolChips(
    symbols: Set<Symbol>,
    selectedCode: String?,
    maxHeight: Dp,
    onSelect: (code: String) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(MIN_CHIP_WIDTH),
        modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight).padding(8.dp)
    ) {
        items(symbols.toList(), key = { it.code }) { symbol ->
            val name = symbolLabel(symbol)
            FilterChip(
                selected = symbol.code == selectedCode,
                onClick = { onSelect(symbol.code) },
                label = { Text(symbol.textGlyph, Modifier.semantics { contentDescription = name }) }
            )
        }
    }
}
