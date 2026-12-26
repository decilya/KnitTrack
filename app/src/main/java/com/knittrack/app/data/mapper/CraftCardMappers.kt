package com.knittrack.app.data.mapper

import com.knittrack.app.data.dto.GaugeDto
import com.knittrack.app.data.dto.CraftCardDto
import com.knittrack.app.data.dto.MeasurementDto
import com.knittrack.app.data.local.entity.CardMeasurementEntity
import com.knittrack.app.data.local.entity.CraftCardEntity
import com.knittrack.app.data.local.entity.CraftCardWithMeasurements
import com.knittrack.app.domain.entity.CardNotes
import com.knittrack.app.domain.entity.Fit
import com.knittrack.app.domain.entity.Gauge
import com.knittrack.app.domain.entity.HeelWidth
import com.knittrack.app.domain.entity.CraftAmount
import com.knittrack.app.domain.entity.CraftCard
import com.knittrack.app.domain.entity.Materials
import com.knittrack.app.domain.entity.Measurement
import com.knittrack.app.domain.entity.MeasurementAxis
import com.knittrack.app.domain.entity.StitchMultiple
import com.knittrack.app.domain.entity.StretchPercent
import com.knittrack.app.domain.entity.Swatch

/** Карточка → строки Room для проекта [projectId]. */
fun CraftCard.toEntity(projectId: Long) = CraftCardWithMeasurements(
    card = CraftCardEntity(
        projectId = projectId,
        recipient = notes.recipient,
        size = notes.size,
        remarks = notes.remarks,
        material = materials.name,
        thickness = materials.thickness,
        colors = materials.colors,
        tool = materials.tool,
        swatchSide = swatch.side.value,
        stitchesBefore = swatch.beforeWash.stitches?.value,
        rowsBefore = swatch.beforeWash.rows?.value,
        stitchesAfter = swatch.afterWash.stitches?.value,
        rowsAfter = swatch.afterWash.rows?.value,
        stretchPercent = fit.stretch.value,
        stitchMultiple = fit.multiple.value,
        heel = fit.heel?.name
    ),
    measurements = measurements.mapIndexed { index, it ->
        CardMeasurementEntity(projectId, index, it.name, it.axis.name, it.centimeters?.value)
    }
)

/** Строки Room → карточка. */
fun CraftCardWithMeasurements.toDomain() = CraftCard(
    notes = CardNotes(card.recipient, card.size, card.remarks),
    materials = Materials(card.material, card.thickness, card.colors, card.tool),
    swatch = Swatch(
        side = amountOrNull(card.swatchSide) ?: Swatch.DEFAULT_SIDE,
        beforeWash = Gauge(amountOrNull(card.stitchesBefore), amountOrNull(card.rowsBefore)),
        afterWash = Gauge(amountOrNull(card.stitchesAfter), amountOrNull(card.rowsAfter))
    ),
    fit = Fit(
        stretch = StretchPercent.createOrDefault(card.stretchPercent),
        multiple = StitchMultiple.createOrDefault(card.stitchMultiple),
        heel = card.heel?.let(HeelWidth::fromNameOrNull)
    ),
    measurements = measurements.sortedBy { it.position }.mapNotNull { measurement(it.name, it.axis, it.centimeters) }
)

/** Карточка → JSON бэкапа. */
fun CraftCard.toDto(projectId: Long) = CraftCardDto(
    projectId = projectId,
    recipient = notes.recipient,
    size = notes.size,
    remarks = notes.remarks,
    material = materials.name,
    thickness = materials.thickness,
    colors = materials.colors,
    tool = materials.tool,
    swatchSide = swatch.side.value,
    beforeWash = swatch.beforeWash.toDto(),
    afterWash = swatch.afterWash.toDto(),
    stretchPercent = fit.stretch.value,
    stitchMultiple = fit.multiple.value,
    heel = fit.heel?.name,
    measurements = measurements.map { MeasurementDto(it.name, it.axis.name, it.centimeters?.value) }
)

/** JSON бэкапа → карточка. Негодные величины считаются незаполненными. */
fun CraftCardDto.toDomain() = CraftCard(
    notes = CardNotes(recipient, size, remarks),
    materials = Materials(material, thickness, colors, tool),
    swatch = Swatch(
        side = amountOrNull(swatchSide) ?: Swatch.DEFAULT_SIDE,
        beforeWash = beforeWash.toDomain(),
        afterWash = afterWash.toDomain()
    ),
    fit = Fit(
        stretch = stretchPercent?.let(StretchPercent::createOrNull) ?: StretchPercent.NONE,
        multiple = stitchMultiple?.let(StitchMultiple::createOrNull) ?: StitchMultiple.ANY,
        heel = heel?.let(HeelWidth::fromNameOrNull)
    ),
    measurements = measurements.orEmpty().mapNotNull { measurement(it.name, it.axis, it.centimeters) }
)

private fun Gauge.toDto() = GaugeDto(stitches?.value, rows?.value)

private fun GaugeDto?.toDomain() = Gauge(amountOrNull(this?.stitches), amountOrNull(this?.rows))

private fun amountOrNull(value: Double?): CraftAmount? = value?.let(CraftAmount::createOrNull)

/** Без названия или оси мерку не к чему отнести, такая пропускается. */
private fun measurement(name: String?, axis: String?, centimeters: Double?): Measurement? {
    val knownAxis = axis?.let(MeasurementAxis::fromNameOrNull)
    return if (name == null || knownAxis == null) null else Measurement(name, knownAxis, amountOrNull(centimeters))
}
