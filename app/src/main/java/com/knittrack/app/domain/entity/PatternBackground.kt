package com.knittrack.app.domain.entity

/**
 * Фоновая картинка под схемой и её калибровка.
 *
 * @property imageUri URI изображения (String, а не android.net.Uri); null — без фона.
 * @property offsetX Смещение по X, конечное число.
 * @property offsetY Смещение по Y, конечное число.
 * @property scale Масштаб, конечное число больше 0.
 */
data class PatternBackground(
    val imageUri: String? = null,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f
) {
    init {
        require(scale.isFinite() && scale > 0f) { "Масштаб фона должен быть конечным числом > 0" }
        require(offsetX.isFinite()) { "Смещение фона по X должно быть конечным числом" }
        require(offsetY.isFinite()) { "Смещение фона по Y должно быть конечным числом" }
    }
}
