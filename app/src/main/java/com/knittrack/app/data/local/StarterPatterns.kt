package com.knittrack.app.data.local

import androidx.annotation.StringRes
import com.knittrack.app.R
import com.knittrack.app.domain.entity.Technique

/** Петля готовой схемы: код символа и цвет, если он важен для узора. */
internal data class StarterStitch(val code: String, val colorHex: String?)

/**
 * Готовая схема, с которой приложение устанавливается.
 *
 * @property uuid Одинаков на всех устройствах: копия с другого телефона обновит
 *   эту же схему, а не добавит вторую.
 * @property chart Ряды снизу вверх, петли слева направо, как видно с лицевой
 *   стороны. Петля записана как `код` или `код#RRGGBB`.
 */
internal data class StarterPattern(
    val uuid: String,
    @StringRes val nameRes: Int,
    val chart: List<String>,
    val technique: Technique = Technique.KNITTING
) {
    /** Разобранные ряды [chart]. */
    val rows: List<List<StarterStitch>> = chart.map { row -> row.split(' ').map(::parseStitch) }

    private fun parseStitch(token: String): StarterStitch {
        val colorAt = token.indexOf('#')
        return if (colorAt < 0) {
            StarterStitch(token, null)
        } else {
            StarterStitch(token.substring(0, colorAt), token.substring(colorAt))
        }
    }
}

private const val ACCENT = "K#FF8A5B"
private const val PLAIN_9 = "K K K K K K K K K"
private const val PLAIN_10 = "K K K K K K K K K K"
private const val PLAIN_18 = "$PLAIN_9 $PLAIN_9"
private const val CABLE_PLAIN = "P P K K K K K K P P"
private const val HORSESHOE_PLAIN = "P P K K K K K K K K P P"

/** Ряд жаккарда: `X` — петля второго цвета. */
private fun colorwork(row: String): String = row.map { if (it == 'X') ACCENT else "K" }.joinToString(" ")

/** Традиционные узоры, схемы составлены для приложения заново. */
internal val STARTER_PATTERNS: List<StarterPattern> = listOf(
    StarterPattern(
        uuid = "3f0c6a52-6d0b-4a0e-9a51-0b6f1c2d7e01",
        nameRes = R.string.starter_rib,
        chart = List(4) { "K K P P K K P P K K P P" }
    ),
    StarterPattern(
        uuid = "8b1f4c1e-2a57-4d3c-8f0a-5c9e7a3b6d02",
        nameRes = R.string.starter_seed,
        chart = listOf("K P K P K P K P K P", "P K P K P K P K P K")
    ),
    StarterPattern(
        uuid = "c2d94e7a-91b6-4f28-b3d1-7e0a4f5c8b03",
        nameRes = R.string.starter_basketweave,
        chart = List(4) { "K K K K P P P P K K K K P P P P" } + List(4) { "P P P P K K K K P P P P K K K K" }
    ),
    StarterPattern(
        uuid = "5a7e3b90-0c4d-4e61-a2f7-18d6b9c0e404",
        nameRes = R.string.starter_cable,
        chart = List(2) { CABLE_PLAIN } + "P P C6F P P" + List(5) { CABLE_PLAIN }
    ),
    StarterPattern(
        uuid = "e6b80d2f-7f35-4c9a-9e14-a3c5f7d21b05",
        nameRes = R.string.starter_horseshoe,
        chart = List(2) { HORSESHOE_PLAIN } + "P P C4F C4B P P" + List(3) { HORSESHOE_PLAIN }
    ),
    StarterPattern(
        uuid = "19c4f7e3-b58a-4d02-8c6b-f0e2d7a94c06",
        nameRes = R.string.starter_mesh,
        chart = listOf(
            "O K2tog O K2tog O K2tog O K2tog O K2tog", PLAIN_10,
            "SSK O SSK O SSK O SSK O SSK O", PLAIN_10
        )
    ),
    StarterPattern(
        uuid = "74d1a9b6-3e2c-4b7f-b058-6c8f0e1d5a07",
        nameRes = R.string.starter_feather,
        chart = listOf(
            PLAIN_18, PLAIN_18,
            "K2tog K2tog K2tog O K O K O K O K O K O K K2tog K2tog K2tog",
            "P P P P P P P P P P P P P P P P P P"
        )
    ),
    StarterPattern(
        uuid = "a0e5c3d8-46f9-4a13-9d72-2b7e9f4c6108",
        nameRes = R.string.starter_chevron,
        chart = listOf(
            "K K K O CDD O K K K", PLAIN_9,
            "K K O K CDD K O K K", PLAIN_9,
            "K O K K CDD K K O K", PLAIN_9,
            "O K K K CDD K K K O", PLAIN_9
        )
    ),
    StarterPattern(
        uuid = "d83b6f04-e1a7-4c5d-86e9-9f1a0c3b7209",
        nameRes = R.string.starter_diamonds,
        chart = listOf(
            "....X...", "...X.X..", "..X...X.", ".X.....X",
            "X.......", ".X.....X", "..X...X.", "...X.X.."
        ).map(::colorwork)
    ),
    StarterPattern(
        uuid = "2c9f7a61-5d80-4be3-a417-e4d6b8f05c10",
        nameRes = R.string.starter_filet,
        chart = List(4) { "DC CH DC CH DC CH DC CH DC CH DC" },
        technique = Technique.CROCHET
    )
)
