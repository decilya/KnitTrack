package com.knittrack.app.presentation.feature_pattern_editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.presentation.common.chart.colorOrDefault

/** Готовые цвета операции и их названия. */
private val PRESET_COLORS = listOf(
    "#FF0000" to R.string.color_red,
    "#FF8C00" to R.string.color_orange,
    "#FFD700" to R.string.color_yellow,
    "#00FF00" to R.string.color_green,
    "#00CED1" to R.string.color_turquoise,
    "#1E90FF" to R.string.color_blue,
    "#8A2BE2" to R.string.color_purple,
    "#FF69B4" to R.string.color_pink,
    "#8B4513" to R.string.color_brown,
    "#000000" to R.string.color_black,
    "#808080" to R.string.color_grey,
    "#FFFFFF" to R.string.color_white
)

/** Кружки готовых цветов; нажимается область 48 dp, TalkBack называет цвет. */
@Composable
internal fun PresetColors(selectedHex: String, onSelect: (hex: String) -> Unit) {
    FlowRow {
        PRESET_COLORS.forEach { (hex, name) ->
            ColorCircle(hex, stringResource(name), hex.equals(selectedHex, ignoreCase = true)) { onSelect(hex) }
        }
    }
}

@Composable
private fun ColorCircle(hex: String, name: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }
            .padding(8.dp)
            .clip(CircleShape)
            .background(colorOrDefault(hex, Color.Gray))
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) colors.primary else colors.outline,
                shape = CircleShape
            )
    )
}
