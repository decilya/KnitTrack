package com.knittrack.app.domain.model

/** Результат отметки ряда. */
sealed class MarkResult {
    /** Ряд отмечен. */
    data object Added : MarkResult()
    /** Ряд уже был отмечен. */
    data object AlreadyExists : MarkResult()
}
