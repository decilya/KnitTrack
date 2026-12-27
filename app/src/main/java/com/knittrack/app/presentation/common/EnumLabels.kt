package com.knittrack.app.presentation.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.knittrack.app.R
import com.knittrack.app.core.localization.systemSymbolNameRes
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.Technique

/** Локализованная подпись техники. Domain не знает про ресурсы — маппинг в Presentation. */
@get:StringRes
internal val Technique.labelRes: Int
    get() = when (this) {
        Technique.KNITTING -> R.string.technique_knitting
        Technique.CROCHET -> R.string.technique_crochet
        Technique.CROSS_STITCH -> R.string.technique_cross_stitch
        Technique.BEADING -> R.string.technique_beading
    }

/** Локализованная подпись направления чтения схемы. */
@get:StringRes
internal val PatternDirection.labelRes: Int
    get() = when (this) {
        PatternDirection.LTR -> R.string.direction_ltr
        PatternDirection.RTL -> R.string.direction_rtl
        PatternDirection.ALTERNATING -> R.string.direction_alternating
    }

/** Название проекта; безымянный подписан на языке приложения. */
@Composable
internal fun projectTitle(name: ProjectName): String =
    if (name == ProjectName.DEFAULT) stringResource(R.string.project_untitled) else name.value

/** Название символа: системного — на языке приложения, своего — как назвал пользователь. */
@Composable
internal fun symbolLabel(symbol: Symbol): String =
    systemSymbolNameRes(symbol.code)?.takeIf { symbol.ownerPatternId == null }?.let { stringResource(it) }
        ?: symbol.displayName

/** Локализованная подпись категории проекта. */
@get:StringRes
internal val Category.labelRes: Int
    get() = when (this) {
        Category.KNITTING -> R.string.category_knitting
        Category.CROCHET -> R.string.category_crochet
        Category.CROSS_STITCH -> R.string.category_cross_stitch
        Category.BEADING -> R.string.category_beading
        Category.MACRAME -> R.string.category_macrame
        Category.OTHER -> R.string.category_other
    }
