package com.knittrack.app.domain.model

import kotlin.math.pow

/** Яркость фона, при которой чёрный и белый знаки одинаково контрастны по WCAG. */
private const val EQUAL_CONTRAST_LUMINANCE = 0.179

/** Виден ли на петле цвета [rgb] чёрный знак лучше белого; правило общее для экрана и файлов. */
fun isBlackReadableOn(rgb: Int): Boolean {
    val luminance = 0.2126 * linear(rgb shr 16) + 0.7152 * linear(rgb shr 8) + 0.0722 * linear(rgb)
    return luminance > EQUAL_CONTRAST_LUMINANCE
}

/** Доля света младшего байта [channel] без гамма-коррекции sRGB. */
private fun linear(channel: Int): Double {
    val share = (channel and 0xFF) / 255.0
    return if (share <= 0.04045) share / 12.92 else ((share + 0.055) / 1.055).pow(2.4)
}
