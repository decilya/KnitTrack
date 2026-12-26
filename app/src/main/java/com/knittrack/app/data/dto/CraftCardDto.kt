package com.knittrack.app.data.dto

import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName

/** Карточка вещи в бэкапе (формат 1.5). Всё, кроме проекта, может отсутствовать. */
@Keep
data class CraftCardDto(
    /** Проект из этого же бэкапа. */
    @SerializedName("projectId") val projectId: Long,
    /** Для кого вяжут. */
    @SerializedName("recipient") val recipient: String? = null,
    /** Размер своими словами. */
    @SerializedName("size") val size: String? = null,
    /** Заметки. */
    @SerializedName("remarks") val remarks: String? = null,
    /** Пряжа, бисер или шнур. */
    @SerializedName("material") val material: String? = null,
    /** Толщина или размер бусин. */
    @SerializedName("thickness") val thickness: String? = null,
    /** Цвета. */
    @SerializedName("colors") val colors: String? = null,
    /** Спицы, крючок или игла. */
    @SerializedName("tool") val tool: String? = null,
    /** Сторона образца, см. */
    @SerializedName("swatchSide") val swatchSide: Double? = null,
    /** Плотность до стирки. */
    @SerializedName("beforeWash") val beforeWash: GaugeDto? = null,
    /** Плотность после стирки. */
    @SerializedName("afterWash") val afterWash: GaugeDto? = null,
    /** Растяжение в процентах. */
    @SerializedName("stretchPercent") val stretchPercent: Double? = null,
    /** Кратность петель. */
    @SerializedName("stitchMultiple") val stitchMultiple: Int? = null,
    /** Имя [com.knittrack.app.domain.entity.HeelWidth]. */
    @SerializedName("heel") val heel: String? = null,
    /** Мерки по порядку. */
    @SerializedName("measurements") val measurements: List<MeasurementDto>? = null
)

/** Петли и ряды образца. */
@Keep
data class GaugeDto(
    /** Петли. */
    @SerializedName("stitches") val stitches: Double? = null,
    /** Ряды. */
    @SerializedName("rows") val rows: Double? = null
)

/** Мерка. */
@Keep
data class MeasurementDto(
    /** Что меряли. */
    @SerializedName("name") val name: String? = null,
    /** Имя [com.knittrack.app.domain.entity.MeasurementAxis]. */
    @SerializedName("axis") val axis: String? = null,
    /** Размер, см. */
    @SerializedName("centimeters") val centimeters: Double? = null
)
