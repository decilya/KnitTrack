package com.knittrack.app.domain.model

import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName

/** Название схемы для списков: сама схема с рядами загружается только при открытии. */
data class PatternSummary(
    val id: PatternId,
    val name: PatternName
)
