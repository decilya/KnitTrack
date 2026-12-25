package com.knittrack.app.domain.entity

/** Суммарное время вязания за день. */
data class DailyStat(
    val dayTimestamp: Long,
    val totalSeconds: Long
)
