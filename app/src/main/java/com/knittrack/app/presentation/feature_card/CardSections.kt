package com.knittrack.app.presentation.feature_card

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.HeelPlan
import com.knittrack.app.domain.entity.HeelWidth

/** Меняет форму карточки. */
internal typealias EditCard = ((CardForm) -> CardForm) -> Unit

/** Образец: сколько петель и рядов в квадрате; у вязаного — до и после стирки. */
@Composable
internal fun SwatchSection(state: CraftCardContract.State, onEdit: EditCard) {
    val form = state.form
    val stitches = state.category.cardTexts.stitches
    val isWashed = state.category.isElastic
    SectionTitle(R.string.card_swatch, if (isWashed) R.string.card_swatch_hint_wash else R.string.card_swatch_hint)
    AmountField(form.swatchSide, R.string.card_swatch_side, Modifier.fillMaxWidth()) { text ->
        onEdit { it.copy(swatchSide = text) }
    }
    if (isWashed) Text(stringResource(R.string.card_before_wash), style = MaterialTheme.typography.labelLarge)
    GaugeRow(stitches, form.beforeWash) { change -> onEdit { it.copy(beforeWash = change(it.beforeWash)) } }
    if (isWashed) {
        Text(stringResource(R.string.card_after_wash), style = MaterialTheme.typography.labelLarge)
        GaugeRow(stitches, form.afterWash) { change -> onEdit { it.copy(afterWash = change(it.afterWash)) } }
    }
    state.card.swatch.stitchesPerCm?.let { Text(stringResource(R.string.card_width_per_cm, it)) }
    state.card.swatch.rowsPerCm?.let { Text(stringResource(R.string.card_height_per_cm, it)) }
}

@Composable
private fun GaugeRow(@StringRes stitches: Int, gauge: GaugeForm, onEdit: ((GaugeForm) -> GaugeForm) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AmountField(gauge.stitches, stitches, Modifier.weight(1f)) { text -> onEdit { it.copy(stitches = text) } }
        AmountField(gauge.rows, R.string.card_rows, Modifier.weight(1f)) { text -> onEdit { it.copy(rows = text) } }
    }
}

private val STRETCH_PRESETS = listOf(
    "0" to R.string.card_stretch_none,
    "3" to R.string.card_stretch_loose,
    "7" to R.string.card_stretch_medium,
    "15" to R.string.card_stretch_tight
)

private val MULTIPLE_PRESETS = listOf(
    "1" to R.string.card_multiple_any,
    "2" to R.string.card_multiple_rib1,
    "4" to R.string.card_multiple_rib2
)

/** Растяжение: готовые варианты и своё число. */
@Composable
internal fun StretchSection(stretch: String, onChange: (String) -> Unit) {
    SectionTitle(R.string.card_stretch, R.string.card_stretch_hint)
    ChoiceRow(STRETCH_PRESETS, stretch, onChange)
    AmountField(stretch, R.string.card_stretch_percent, Modifier.fillMaxWidth(), CardForm::isStretchValid, onChange)
}

/** Кратность: число для узора, а у вязаного ещё и готовые варианты для резинки. */
@Composable
internal fun MultipleSection(multiple: String, hasRibbing: Boolean, onChange: (String) -> Unit) {
    SectionTitle(R.string.card_multiple, R.string.card_multiple_hint)
    if (hasRibbing) ChoiceRow(MULTIPLE_PRESETS, multiple, onChange)
    AmountField(multiple, R.string.card_multiple_number, Modifier.fillMaxWidth(), CardForm::isMultipleValid, onChange)
}

private val HEELS = listOf(
    null to R.string.card_heel_none,
    HeelWidth.NARROW to R.string.card_heel_narrow,
    HeelWidth.MEDIUM to R.string.card_heel_medium,
    HeelWidth.WIDE to R.string.card_heel_wide
)

/** Пятка носка: [plan] есть, если хватает обхвата и образца. */
@Composable
internal fun HeelSection(selected: HeelWidth?, plan: HeelPlan?, onSelect: (HeelWidth?) -> Unit) {
    SectionTitle(R.string.card_heel, R.string.card_heel_hint)
    ChoiceRow(HEELS, selected, onSelect)
    if (plan != null) ResultText(stringResource(R.string.card_heel_plan, plan.stitches, plan.rows))
}

/** Варианты, из которых выбран один. */
@Composable
private fun <T> ChoiceRow(options: List<Pair<T, Int>>, selected: T, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(stringResource(label)) }
            )
        }
    }
}

/** Заголовок раздела с пояснением. */
@Composable
internal fun SectionTitle(@StringRes title: Int, @StringRes hint: Int) {
    Text(
        text = stringResource(title),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 12.dp)
    )
    Text(
        text = stringResource(hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Итог расчёта. */
@Composable
internal fun ResultText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
    )
}

/** Поле с мерой, бывает дробной; непонятное число подсвечено. */
@Composable
internal fun AmountField(
    value: String,
    @StringRes label: Int,
    modifier: Modifier = Modifier,
    isValid: (String) -> Boolean = CardForm::isAmountValid,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        isError = !isValid(value),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}
