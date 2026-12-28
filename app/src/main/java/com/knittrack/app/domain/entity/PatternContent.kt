package com.knittrack.app.domain.entity

/**
 * Содержимое схемы: ряды, раппорты и легенда.
 *
 * Инварианты: ряды упорядочены по возрастанию номера (детерминизм
 * ALTERNATING), их id уникальны; коды символов легенды и раппортов уникальны
 * (равенство data class по всем полям этого не гарантирует).
 *
 * @property legend Символы, использованные в схеме (ссылки, не владение).
 * @property rows Ряды по возрастанию номера.
 * @property repeats Раппорты; порядок не семантичен.
 */
data class PatternContent(
    val legend: Set<Symbol> = emptySet(),
    val rows: List<PatternRow> = emptyList(),
    val repeats: List<PatternRepeat> = emptyList()
) {
    init {
        require(rows.zipWithNext().all { (a, b) -> a.rowNumber.value < b.rowNumber.value }) {
            "Ряды схемы должны быть упорядочены по rowNumber по возрастанию"
        }
        require(rows.map { it.id }.toSet().size == rows.size) {
            "В схеме не может быть двух PatternRow с одинаковым id"
        }
        require(legend.map { it.code }.toSet().size == legend.size) {
            "В legend не может быть двух Symbol с одинаковым code"
        }
        require(repeats.map { it.code }.toSet().size == repeats.size) {
            "В repeats не может быть двух PatternRepeat с одинаковым code"
        }
    }

    /** Индексы рядов; lazy — не входит в equals и hashCode. */
    private val rowIndexes: Map<PatternRowId, Int> by lazy {
        rows.mapIndexed { index, row -> row.id to index }.toMap()
    }

    /** Ширина схемы в колонках: символ занимает и свою колонку, и соседние. */
    val columnCount: Int by lazy {
        rows.flatMap { it.operations }
            .fold(0) { widest, operation -> maxOf(widest, operation.columnStart.value + operation.effectiveColumnSpan.value) }
    }

    /** Высота схемы в рядах: высокий символ может выступать за последний ряд. */
    val rowExtent: Int by lazy {
        rows.flatMapIndexed { index, row -> row.operations.map { index + it.effectiveRowSpan.value } }
            .fold(rows.size) { highest, end -> maxOf(highest, end) }
    }

    /** Ряд по идентификатору или null. */
    fun findRowById(id: PatternRowId): PatternRow? = rows.firstOrNull { it.id == id }

    /** Символ легенды по коду или null. */
    fun findSymbolByCode(code: String): Symbol? = legend.firstOrNull { it.code == code }

    /**
     * Порядковый номер ряда (с нуля).
     *
     * @throws IllegalArgumentException если ряда нет в схеме.
     */
    fun indexOf(row: PatternRow): Int =
        requireNotNull(rowIndexes[row.id]) { "PatternRow с id=${row.id.value} не найден в схеме" }

    /** Пределы размера схемы. */
    companion object {
        /** Больше рядов в схеме не бывает: такую ни нарисовать, ни прочесть. */
        const val MAX_ROWS = 999
    }
}
