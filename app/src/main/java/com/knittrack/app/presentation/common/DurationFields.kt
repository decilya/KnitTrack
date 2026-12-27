package com.knittrack.app.presentation.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.Duration

/** Время, как его набирают: часы и минуты. Пустое поле — ноль. */
internal data class DurationForm(val hours: String, val minutes: String) {

    /**
     * Набранное время или null, если это не время.
     *
     * Секунд в форме нет, поэтому нетронутая форма возвращает [original] без округления.
     */
    fun toDuration(original: Duration): Duration? {
        if (this == of(original)) return original
        val wholeHours = hours.toNumberIn(0L..MAX_HOURS)
        val restMinutes = minutes.toNumberIn(0L until MINUTES_IN_HOUR)
        return if (wholeHours == null || restMinutes == null) {
            null
        } else {
            Duration.create((wholeHours * MINUTES_IN_HOUR + restMinutes) * SECONDS_IN_MINUTE)
        }
    }

    /** Заполнение формы. */
    companion object {
        private const val MAX_HOURS = 999L
        private const val MINUTES_IN_HOUR = 60L
        private const val SECONDS_IN_MINUTE = 60L

        /** Форма с временем [duration]. */
        fun of(duration: Duration): DurationForm {
            val minutes = duration.seconds / SECONDS_IN_MINUTE
            return DurationForm("${minutes / MINUTES_IN_HOUR}", "${minutes % MINUTES_IN_HOUR}")
        }
    }
}

/** Число в пределах [range]; пустая строка — ноль, остальное — null. */
internal fun String.toNumberIn(range: LongRange): Long? =
    if (isBlank()) 0L else trim().toLongOrNull()?.takeIf { it in range }

/** Поля часов и минут. */
@Composable
internal fun DurationFields(form: DurationForm, isError: Boolean, onChange: (DurationForm) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField(R.string.duration_hours, form.hours, isError, Modifier.weight(1f)) {
            onChange(form.copy(hours = it))
        }
        NumberField(R.string.duration_minutes, form.minutes, isError, Modifier.weight(1f)) {
            onChange(form.copy(minutes = it))
        }
    }
}

/** Однострочное поле целого числа с подписью [label]. */
@Composable
internal fun NumberField(
    label: Int,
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
