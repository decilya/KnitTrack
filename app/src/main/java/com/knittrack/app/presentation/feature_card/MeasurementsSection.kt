package com.knittrack.app.presentation.feature_card

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.MeasurementAxis

/** Мерки: обхваты сразу пересчитываются в петли, длины — в ряды. */
@Composable
internal fun MeasurementsSection(state: CraftCardContract.State, onEdit: EditCard) {
    SectionTitle(R.string.card_measurements, state.category.cardTexts.measurementsHint)
    val measurements = state.form.measurements
    measurements.forEachIndexed { index, measurement ->
        MeasurementCard(
            measurement = measurement,
            result = state.resultFor(measurement),
            onChange = { changed ->
                onEdit { it.copy(measurements = it.measurements.mapIndexed { i, old -> if (i == index) changed else old }) }
            },
            onDelete = { onEdit { it.copy(measurements = it.measurements.filterIndexed { i, _ -> i != index }) } }
        )
    }
    AddMeasurement(state.category.cardTexts.measurements, measurements.map { it.name }) { added ->
        onEdit { it.copy(measurements = it.measurements + added) }
    }
}

/** Частые мерки, которых ещё нет в карточке, и пустая строка для своей. */
@Composable
private fun AddMeasurement(common: List<CommonMeasurement>, used: List<String>, onAdd: (MeasurementForm) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        common.forEach { (label, axis) ->
            val name = stringResource(label)
            if (name !in used) AssistChip(onClick = { onAdd(MeasurementForm(name, axis)) }, label = { Text("+ $name") })
        }
        AssistChip(onClick = { onAdd(MeasurementForm()) }, label = { Text("+ " + stringResource(R.string.measure_custom)) })
    }
}

/** Одна мерка: что, сколько, во что пересчитать и результат. */
@Composable
private fun MeasurementCard(
    measurement: MeasurementForm,
    result: String?,
    onChange: (MeasurementForm) -> Unit,
    onDelete: () -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = measurement.name,
                    onValueChange = { onChange(measurement.copy(name = it)) },
                    label = { Text(stringResource(R.string.measure_name)) },
                    singleLine = true,
                    modifier = Modifier.weight(NAME_WEIGHT)
                )
                NumberField(measurement.centimeters, R.string.measure_cm, Modifier.weight(1f)) {
                    onChange(measurement.copy(centimeters = it))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, stringResource(R.string.measure_delete, measurement.name))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AxisChip(measurement, MeasurementAxis.WIDTH, R.string.measure_to_width, onChange)
                AxisChip(measurement, MeasurementAxis.LENGTH, R.string.measure_to_rows, onChange)
            }
            if (result != null) ResultText(result)
        }
    }
}

@Composable
private fun AxisChip(
    measurement: MeasurementForm,
    axis: MeasurementAxis,
    label: Int,
    onChange: (MeasurementForm) -> Unit
) {
    FilterChip(
        selected = measurement.axis == axis,
        onClick = { onChange(measurement.copy(axis = axis)) },
        label = { Text(stringResource(label), style = MaterialTheme.typography.labelMedium) }
    )
}

/** Расчёт для мерки словами; null — считать пока не из чего. */
@Composable
private fun CraftCardContract.State.resultFor(form: MeasurementForm): String? {
    val measurement = form.toMeasurement()
    val units = if (measurement.axis == MeasurementAxis.WIDTH) category.cardTexts.count else R.plurals.card_result_rows
    val cord = if (category == Category.MACRAME) card.cordFor(measurement) else null
    val fabric = if (category == Category.CROSS_STITCH) card.fabricFor(measurement) else null
    return listOfNotNull(
        card.countFor(measurement)?.let { pluralStringResource(units, it, it) },
        card.lengthOnNeedles(measurement)?.let { stringResource(R.string.card_before_wash_length, it) },
        cord?.let { stringResource(R.string.card_cord_length, it, it * 2) },
        fabric?.let { stringResource(R.string.card_fabric_length, it) }
    ).joinToString("; ").ifEmpty { null }
}

private const val NAME_WEIGHT = 1.8f
