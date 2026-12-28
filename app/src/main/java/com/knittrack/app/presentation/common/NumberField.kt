package com.knittrack.app.presentation.common

import androidx.annotation.StringRes
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType

/** Число в пределах [range]; пустая строка — ноль, остальное — null. */
internal fun String.toNumberIn(range: LongRange): Long? =
    if (isBlank()) 0L else trim().toLongOrNull()?.takeIf { it in range }

/** Однострочное поле целого числа с подписью [label]. */
@Composable
internal fun NumberField(
    @StringRes label: Int,
    value: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        isError = isError,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}
