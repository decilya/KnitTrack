package com.knittrack.app.domain.entity

/**
 * Узор повторяется каждые [rows] рядов: «убавка каждые 6 рядов».
 *
 * Место в повторе вычисляется из рядов проекта и не хранится, поэтому разойтись им негде.
 */
@JvmInline
value class RowRepeat private constructor(val rows: Int) {

    /** Место в повторе, когда связано [knitted] рядов; null — ещё не начали. */
    fun at(knitted: RowCount): RepeatPosition? {
        if (knitted == RowCount.ZERO) return null
        val index = knitted.value - 1
        return RepeatPosition(row = index % rows + 1, rowsInRepeat = rows, repeat = index / rows + 1)
    }

    /** Создание с проверкой границ. */
    companion object {
        /** Самый длинный повтор. */
        const val MAX_ROWS = 1_000

        /** Повтор или null вне 1..[MAX_ROWS]. */
        fun createOrNull(rows: Int): RowRepeat? = if (rows in 1..MAX_ROWS) RowRepeat(rows) else null

        /** Повтор; вне 1..[MAX_ROWS] — IllegalArgumentException. */
        fun create(rows: Int): RowRepeat = requireNotNull(createOrNull(rows)) { "Повтор вне 1..$MAX_ROWS: $rows" }
    }
}

/**
 * Последний связанный ряд внутри повтора.
 *
 * @property row Номер ряда в повторе, с единицы.
 * @property rowsInRepeat Рядов в повторе.
 * @property repeat Номер повтора, с единицы.
 */
data class RepeatPosition(val row: Int, val rowsInRepeat: Int, val repeat: Int) {
    /** Повтор закончен этим рядом. */
    val isLastRow: Boolean get() = row == rowsInRepeat
}
