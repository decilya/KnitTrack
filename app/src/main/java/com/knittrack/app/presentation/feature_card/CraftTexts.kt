package com.knittrack.app.presentation.feature_card

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import com.knittrack.app.R
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.MeasurementAxis

/** Мерка, которую предлагают одним нажатием. */
internal typealias CommonMeasurement = Pair<Int, MeasurementAxis>

/**
 * Слова карточки, свои у каждого вида работы.
 *
 * @property stitches Чем меряют ширину: петлями, бусинами, узлами.
 * @property count Итог в тех же единицах.
 * @property measurements Частые мерки; остальные добавляют пустой строкой.
 */
internal data class CraftTexts(
    @StringRes val material: Int,
    @StringRes val thickness: Int,
    @StringRes val tool: Int,
    @StringRes val stitches: Int,
    @PluralsRes val count: Int,
    @StringRes val measurementsHint: Int,
    val measurements: List<CommonMeasurement>
)

private val KNITTED_MEASUREMENTS = listOf(
    R.string.measure_leg to MeasurementAxis.WIDTH,
    R.string.measure_heel_diagonal to MeasurementAxis.WIDTH,
    R.string.measure_sock_height to MeasurementAxis.LENGTH,
    R.string.measure_foot_length to MeasurementAxis.LENGTH,
    R.string.measure_head to MeasurementAxis.WIDTH,
    R.string.measure_chest to MeasurementAxis.WIDTH,
    R.string.measure_garment_length to MeasurementAxis.LENGTH,
    R.string.measure_sleeve_length to MeasurementAxis.LENGTH
)

private val FLAT_MEASUREMENTS = listOf(
    R.string.measure_width to MeasurementAxis.WIDTH,
    R.string.measure_length to MeasurementAxis.LENGTH
)

private val JEWELLERY_MEASUREMENTS = listOf(
    R.string.measure_wrist to MeasurementAxis.LENGTH,
    R.string.measure_neck to MeasurementAxis.LENGTH
) + FLAT_MEASUREMENTS

/** Слова карточки для этого вида работы. */
internal val Category.cardTexts: CraftTexts
    get() = when (this) {
        Category.KNITTING -> knitted(R.string.card_needles)
        Category.CROCHET -> knitted(R.string.card_hook)
        Category.CROSS_STITCH -> CraftTexts(
            material = R.string.card_threads,
            thickness = R.string.card_canvas,
            tool = R.string.card_needle,
            stitches = R.string.card_crosses,
            count = R.plurals.card_result_crosses,
            measurementsHint = R.string.card_measurements_hint_canvas,
            measurements = FLAT_MEASUREMENTS
        )
        Category.BEADING -> CraftTexts(
            material = R.string.card_beads,
            thickness = R.string.card_bead_size,
            tool = R.string.card_beading_tool,
            stitches = R.string.card_beads_count,
            count = R.plurals.card_result_beads,
            measurementsHint = R.string.card_measurements_hint_clasp,
            measurements = JEWELLERY_MEASUREMENTS
        )
        Category.MACRAME -> CraftTexts(
            material = R.string.card_cord,
            thickness = R.string.card_cord_thickness,
            tool = R.string.card_tool,
            stitches = R.string.card_knots,
            count = R.plurals.card_result_knots,
            measurementsHint = R.string.card_measurements_hint_cord,
            measurements = JEWELLERY_MEASUREMENTS
        )
        Category.OTHER -> CraftTexts(
            material = R.string.card_material,
            thickness = R.string.card_thickness,
            tool = R.string.card_tool,
            stitches = R.string.card_stitches,
            count = R.plurals.card_result_stitches,
            measurementsHint = R.string.card_measurements_hint,
            measurements = FLAT_MEASUREMENTS
        )
    }

private fun knitted(@StringRes tool: Int) = CraftTexts(
    material = R.string.card_yarn,
    thickness = R.string.card_yarn_thickness,
    tool = tool,
    stitches = R.string.card_stitches,
    count = R.plurals.card_result_stitches,
    measurementsHint = R.string.card_measurements_hint,
    measurements = KNITTED_MEASUREMENTS
)
