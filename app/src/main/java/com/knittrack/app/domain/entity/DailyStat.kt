package com.knittrack.app.domain.entity

import java.time.LocalDate

/** Сколько связано за один день по часам пользователя. */
data class DailyStat(
    val day: LocalDate,
    val time: Duration,
    val rows: RowCount
)
