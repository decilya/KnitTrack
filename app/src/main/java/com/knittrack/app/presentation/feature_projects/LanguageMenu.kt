package com.knittrack.app.presentation.feature_projects

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.core.localization.LanguageOption

/** Кнопка с кодом языка. Языки в списке названы на них самих, чтобы свой нашёл каждый. */
@Composable
internal fun LanguageMenu(languages: List<LanguageOption>, current: String, onChoose: (String) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { isOpen = true }) {
            Icon(Icons.Default.Language, contentDescription = stringResource(R.string.settings_language))
            Text(current.uppercase(), Modifier.padding(start = 4.dp))
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            languages.forEach { language ->
                DropdownMenuItem(
                    text = { Text(language.displayName) },
                    trailingIcon = {
                        if (language.code == current) Icon(Icons.Default.Check, contentDescription = null)
                    },
                    onClick = {
                        isOpen = false
                        onChoose(language.code)
                    }
                )
            }
        }
    }
}
