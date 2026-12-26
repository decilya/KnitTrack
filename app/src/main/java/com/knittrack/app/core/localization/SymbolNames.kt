package com.knittrack.app.core.localization

import androidx.annotation.StringRes
import com.knittrack.app.R

/** Название системного символа по его коду или `null`, если такого символа нет. */
@StringRes
internal fun systemSymbolNameRes(code: String): Int? = SYSTEM_SYMBOL_NAMES[code]

private val SYSTEM_SYMBOL_NAMES = mapOf(
    "K" to R.string.symbol_knit,
    "P" to R.string.symbol_purl,
    "O" to R.string.symbol_yarn_over,
    "K2tog" to R.string.symbol_k2tog,
    "SSK" to R.string.symbol_ssk,
    "SL" to R.string.symbol_slip,
    "CDD" to R.string.symbol_cdd,
    "C4F" to R.string.symbol_c4f,
    "C4B" to R.string.symbol_c4b,
    "C6F" to R.string.symbol_c6f,
    "C6B" to R.string.symbol_c6b,
    "CH" to R.string.symbol_chain,
    "SC" to R.string.symbol_single_crochet,
    "DC" to R.string.symbol_double_crochet
)
