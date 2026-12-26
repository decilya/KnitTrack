package com.knittrack.app.data.repository

import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.data.local.AppDatabase
import com.knittrack.app.data.local.PatternDao
import com.knittrack.app.data.local.PatternRepeatDao
import com.knittrack.app.data.local.SymbolDao
import com.knittrack.app.data.local.entity.PatternEntity
import com.knittrack.app.data.local.entity.PatternOperationEntity
import com.knittrack.app.data.local.entity.PatternRepeatEntity
import com.knittrack.app.data.local.entity.PatternRowEntity
import com.knittrack.app.data.local.entity.SymbolEntity
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.SQLException

/**
 * Юнит-тесты для [PatternRepositoryImpl].
 *
 * Проверяют сборку агрегата [Pattern] из 4 таблиц: patterns + rows +
 * symbols (legend) + pattern_repeats, а также обработку ошибок
 * (NotFound, DatabaseError).
 *
 * [getPatternById] делает 5 запросов, все 3 DAO замоканы.
 */
class PatternRepositoryImplTest {

    private val database: AppDatabase = mockk(relaxed = true)
    private val patternDao: PatternDao = mockk()
    private val symbolDao: SymbolDao = mockk()
    private val patternRepeatDao: PatternRepeatDao = mockk()
    private val repository = PatternRepositoryImpl(database, patternDao, symbolDao, patternRepeatDao, FakeTimeProvider())

    private fun stubPatternShell() {
        coEvery { patternDao.getPatternById(1L) } returns entity
        coEvery { patternDao.getRowsForPattern(1L) } returns rows
        coEvery { symbolDao.getSymbolsForPattern(1L) } returns symbols
        coEvery { patternRepeatDao.getRepeatsForPattern(1L) } returns emptyList()
    }

    private fun operation(rowId: Long, column: Int) = PatternOperationEntity(
        patternRowId = rowId,
        columnStart = column,
        symbolCode = "K"
    )

    private val entity = PatternEntity(
        id = 1L,
        name = "Схема",
        technique = "KNITTING",
        direction = "LTR",
        isReversible = false
    )
    private val rows = listOf(
        PatternRowEntity(id = 10L, patternId = 1L, rowNumber = 1),
        PatternRowEntity(id = 11L, patternId = 1L, rowNumber = 2)
    )
    private val symbols = listOf(
        SymbolEntity(code = "K", displayName = "Лицевая", textGlyph = "V", category = "STANDARD")
    )
    private val repeats = listOf(
        PatternRepeatEntity(patternId = 1L, code = "A", stitchCount = 10, rowCount = 4)
    )

    /**
     * Найденный pattern возвращается с непустыми legend и repeats.
     */
    @Test
    fun getPatternById_found_returnsPatternWithRowsAndLegendAndRepeats() = runTest {
        coEvery { patternDao.getPatternById(1L) } returns entity
        coEvery { patternDao.getRowsForPattern(1L) } returns rows
        coEvery { symbolDao.getSymbolsForPattern(1L) } returns symbols
        coEvery { patternRepeatDao.getRepeatsForPattern(1L) } returns repeats
        coEvery { patternDao.getAllOperationsForPattern(any()) } returns emptyList()

        val result = repository.getPatternById(PatternId.create(1L))

        assertTrue(result is Result.Success)
        val pattern = (result as Result.Success).data
        assertEquals(2, pattern.content.rows.size)
        assertEquals(1, pattern.content.legend.size)
        assertEquals(SymbolCategory.STANDARD, pattern.content.legend.first().category)
        assertEquals(1, pattern.content.repeats.size)
        assertEquals("A", pattern.content.repeats.first().code)
    }

    /**
     * Пустые таблицы symbols/pattern_repeats — не ошибка, Pattern валиден.
     */
    @Test
    fun getPatternById_found_returnsEmptyLegendAndRepeats_whenDbEmpty() = runTest {
        coEvery { patternDao.getPatternById(1L) } returns entity
        coEvery { patternDao.getRowsForPattern(1L) } returns rows
        coEvery { symbolDao.getSymbolsForPattern(1L) } returns emptyList()
        coEvery { patternRepeatDao.getRepeatsForPattern(1L) } returns emptyList()
        coEvery { patternDao.getAllOperationsForPattern(any()) } returns emptyList()

        val result = repository.getPatternById(PatternId.create(1L))

        assertTrue(result is Result.Success)
        val pattern = (result as Result.Success).data
        assertTrue(pattern.content.legend.isEmpty())
        assertTrue(pattern.content.repeats.isEmpty())
    }

    /**
     * Схема не найдена — NotFoundError, без обращения к rows/symbols/repeats.
     */
    @Test
    fun getPatternById_notFound_returnsNotFoundError() = runTest {
        coEvery { patternDao.getPatternById(99L) } returns null

        val result = repository.getPatternById(PatternId.create(99L))

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.NotFoundError)
    }

    /**
     * Сбой БД при первом запросе — DatabaseError, без утечки throwable.
     */
    @Test
    fun getPatternById_sqlException_returnsDatabaseError() = runTest {
        coEvery { patternDao.getPatternById(1L) } throws SQLException("boom")

        val result = repository.getPatternById(PatternId.create(1L))

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.DatabaseError)
    }

    /** Операции попадают в свой ряд. */
    @Test
    fun getPatternById_includesOperationsOnMatchingRow() = runTest {
        stubPatternShell()
        coEvery { patternDao.getAllOperationsForPattern(1L) } returns listOf(
            operation(rowId = 10L, column = 0),
            operation(rowId = 10L, column = 5)
        )

        val pattern = (repository.getPatternById(PatternId.create(1L)) as Result.Success).data
        val row10 = pattern.content.rows.first { it.id.value == 10L }
        val row11 = pattern.content.rows.first { it.id.value == 11L }

        assertEquals(2, row10.operations.size)
        assertEquals(0, row10.operations[0].columnStart.value)
        assertEquals(5, row10.operations[1].columnStart.value)
        assertEquals("K", row10.operations[0].symbol.code)
        assertTrue(row11.operations.isEmpty())
    }

    /** Порядок операций из DAO сохраняется. */
    @Test
    fun getPatternById_keepsDaoOrderInsideRow() = runTest {
        stubPatternShell()
        coEvery { patternDao.getAllOperationsForPattern(1L) } returns listOf(
            operation(rowId = 10L, column = 5),
            operation(rowId = 10L, column = 0)
        )

        val pattern = (repository.getPatternById(PatternId.create(1L)) as Result.Success).data
        val starts = pattern.content.rows.first { it.id.value == 10L }.operations.map { it.columnStart.value }

        assertEquals(listOf(5, 0), starts)
    }

    /** Отсутствующий символ даёт ошибку базы данных. */
    @Test
    fun getPatternById_missingSymbol_returnsDatabaseError() = runTest {
        coEvery { patternDao.getPatternById(1L) } returns entity
        coEvery { patternDao.getRowsForPattern(1L) } returns rows
        coEvery { symbolDao.getSymbolsForPattern(1L) } returns emptyList()
        coEvery { patternRepeatDao.getRepeatsForPattern(1L) } returns emptyList()
        coEvery { patternDao.getAllOperationsForPattern(1L) } returns listOf(
            operation(rowId = 10L, column = 0)
        )

        val result = repository.getPatternById(PatternId.create(1L))

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.DatabaseError)
    }

    /**
     * getOperationSpansForRow мапит проекции в OperationSpan с VO.
     */
    @Test
    fun getOperationSpansForRow_mapsProjections() = runTest {
        coEvery { patternDao.getOperationSpansForRow(10L) } returns listOf(
            com.knittrack.app.data.local.OperationSpanProjection(columnStart = 0, effectiveSpan = 1),
            com.knittrack.app.data.local.OperationSpanProjection(columnStart = 2, effectiveSpan = 3)
        )

        val result = repository.getOperationSpansForRow(PatternRowId.create(10L))

        assertTrue(result is Result.Success)
        val spans = (result as Result.Success).data
        assertEquals(2, spans.size)
        assertEquals(0, spans[0].columnStart.value)
        assertEquals(1, spans[0].span.value)
        assertEquals(2, spans[1].columnStart.value)
        assertEquals(3, spans[1].span.value)
    }

    /**
     * Пустой список операций — не ошибка.
     */
    @Test
    fun getOperationSpansForRow_empty() = runTest {
        coEvery { patternDao.getOperationSpansForRow(10L) } returns emptyList()

        val result = repository.getOperationSpansForRow(PatternRowId.create(10L))

        assertTrue(result is Result.Success)
        assertTrue((result as Result.Success).data.isEmpty())
    }

    /**
     * Сбой БД при getOperationSpansForRow — DatabaseError.
     */
    @Test
    fun getOperationSpansForRow_sqlException() = runTest {
        coEvery { patternDao.getOperationSpansForRow(10L) } throws SQLException("boom")

        val result = repository.getOperationSpansForRow(PatternRowId.create(10L))

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.DatabaseError)
    }

    /**
     * addOperation делегирует в DAO и возвращает Success.
     */
    @Test
    fun addOperation_success() = runTest {
        coEvery { patternDao.insertOperationOrThrow(any()) } returns Unit

        val op = PatternOperation(
            patternRowId = PatternRowId.create(10L),
            columnStart = ColumnStart.create(0),
            symbol = Symbol(
                code = "K",
                displayName = "Лицевая",
                textGlyph = "V",
                category = SymbolCategory.STANDARD,
                defaultColumnSpan = Span.ONE
            )
        )
        val result = repository.addOperation(op)

        assertTrue(result is Result.Success)
    }

    /**
     * Сбой БД при addOperation — DatabaseError.
     */
    @Test
    fun addOperation_sqlException() = runTest {
        coEvery { patternDao.insertOperationOrThrow(any()) } throws SQLException("boom")

        val op = PatternOperation(
            patternRowId = PatternRowId.create(10L),
            columnStart = ColumnStart.create(0),
            symbol = Symbol(
                code = "K",
                displayName = "Лицевая",
                textGlyph = "V",
                category = SymbolCategory.STANDARD
            )
        )
        val result = repository.addOperation(op)

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.DatabaseError)
    }

    /** Сущности преобразуются в краткие описания. */
    @Test
    fun getAllPatternSummariesMapsEntitiesToSummaries() = runTest {
        coEvery { patternDao.getAllPatternsFlow() } returns kotlinx.coroutines.flow.flowOf(listOf(entity))

        val summaries = repository.getAllPatternSummaries().first()

        assertEquals(1, summaries.size)
        assertEquals(1L, summaries[0].id.value)
        assertEquals("Схема", summaries[0].name.value)
    }

    /** Ноль удалённых строк даёт «не найдено». */
    @Test
    fun deleteOperation_rows0_returnsNotFoundError() = runTest {
        coEvery { patternDao.deleteOperation(10L, 0) } returns 0

        val result = repository.deleteOperation(PatternRowId.create(10L), ColumnStart.create(0))

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.NotFoundError)
    }

    /** Одна удалённая строка — успех. */
    @Test
    fun deleteOperation_rows1_returnsSuccess() = runTest {
        coEvery { patternDao.deleteOperation(10L, 0) } returns 1

        val result = repository.deleteOperation(PatternRowId.create(10L), ColumnStart.create(0))

        assertTrue(result is Result.Success)
    }
}
