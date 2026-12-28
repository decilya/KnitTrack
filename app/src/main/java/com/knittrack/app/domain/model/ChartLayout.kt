package com.knittrack.app.domain.model

import com.knittrack.app.domain.entity.PatternContent
import com.knittrack.app.domain.entity.PatternOperation

/** Место на сетке схемы в клетках; [top] отсчитывается сверху вниз. */
data class ChartArea(val column: Int, val top: Int, val columns: Int, val rows: Int) {

    /** Лежит ли клетка внутри. */
    fun contains(cellColumn: Int, cellTop: Int): Boolean =
        cellColumn in column until column + columns && cellTop in top until top + rows

    /** Есть ли с [other] общие клетки. */
    fun overlaps(other: ChartArea): Boolean =
        column < other.column + other.columns && other.column < column + columns &&
            top < other.top + other.rows && other.top < top + rows
}

/** Петля схемы и её место на сетке. */
data class PlacedOperation(val operation: PatternOperation, val area: ChartArea)

/**
 * Раскладка схемы, общая для экрана и файлов: первый ряд внизу, как принято в вязании.
 *
 * @property content Содержимое схемы.
 */
data class ChartLayout(val content: PatternContent) {

    /** Высота сетки в клетках: высокий символ может выступать над последним рядом. */
    val height: Int = content.rowExtent

    /** Строка сетки, на которой стоит ряд с индексом [rowIndex]. */
    fun topOf(rowIndex: Int): Int = height - 1 - rowIndex

    /** Индекс ряда на строке [top] или `null`, если рядов там нет. */
    fun rowIndexAt(top: Int): Int? = (height - 1 - top).takeIf { it in content.rows.indices }

    /** Петли в порядке отрисовки: высокие последними, чтобы их не перекрыли соседние ряды. */
    val operations: List<PlacedOperation> by lazy {
        content.rows
            .flatMapIndexed { rowIndex, row -> row.operations.map { PlacedOperation(it, it.areaAt(rowIndex)) } }
            .sortedBy { it.area.rows > 1 }
    }

    /** Петля, которую видно в клетке: широкая и высокая занимают несколько. `null` — клетка пуста. */
    fun operationAt(rowIndex: Int, column: Int): PatternOperation? =
        operations.lastOrNull { it.area.contains(column, topOf(rowIndex)) }?.operation

    private fun PatternOperation.areaAt(rowIndex: Int) = ChartArea(
        column = columnStart.value,
        top = topOf(rowIndex) - effectiveRowSpan.value + 1,
        columns = effectiveColumnSpan.value,
        rows = effectiveRowSpan.value
    )
}
