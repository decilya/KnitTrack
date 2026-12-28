package com.knittrack.app.data.repository

import com.knittrack.app.core.common.FakeTimeProvider
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.data.local.AppDatabase
import com.knittrack.app.data.local.DatabaseCallback
import com.knittrack.app.data.local.entity.PatternEntity
import com.knittrack.app.data.local.entity.PatternRowEntity
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Перенумерация рядов и символы схемы на настоящей базе: UNIQUE по
 * `(pattern_id, row_number)` моками не проверить.
 */
@RunWith(RobolectricTestRunner::class)
class PatternRowNumberingRoomTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: PatternRepositoryImpl

    /** Две схемы: в первой ряды 11..15 с номерами 1..5. */
    @Before
    fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(DatabaseCallback)
            .build()
        repository = PatternRepositoryImpl(db, db.patternDao(), db.symbolDao(), db.patternRepeatDao(), FakeTimeProvider())
        listOf(PATTERN_ID, OTHER_PATTERN_ID).forEach { id ->
            db.patternDao().insertPatternOrThrow(
                PatternEntity(id = id, name = "Схема $id", technique = "KNITTING", direction = "LTR", isReversible = false, uuid = "pattern-$id")
            )
        }
        db.patternDao().insertRowsOrThrow((1..5).map { PatternRowEntity(id = 10L + it, patternId = PATTERN_ID, rowNumber = it) })
        db.patternDao().insertRowsOrThrow(listOf(PatternRowEntity(id = 21L, patternId = OTHER_PATTERN_ID, rowNumber = 4)))
    }

    /** Закрывает базу. */
    @After
    fun tearDown() = db.close()

    private suspend fun rowIdsInOrder(): List<Long> {
        val rows = db.patternDao().getRowsForPattern(PATTERN_ID)
        assertEquals((1..rows.size).toList(), rows.map { it.rowNumber })
        return rows.map { it.id }
    }

    private suspend fun move(rowId: Long, newNumber: Int): Result<Unit> = repository.updateRowNumber(
        PatternId.create(PATTERN_ID), PatternRowId.create(rowId), RowNumber.create(newNumber)
    )

    /** Перенос к началу сдвигает промежуточные ряды вниз по схеме. */
    @Test
    fun moveTowardsStart() = runTest {
        assertEquals(Result.Success(Unit), move(rowId = 14L, newNumber = 1))

        assertEquals(listOf(14L, 11L, 12L, 13L, 15L), rowIdsInOrder())
    }

    /** Перенос к концу сдвигает промежуточные ряды к началу. */
    @Test
    fun moveTowardsEnd() = runTest {
        assertEquals(Result.Success(Unit), move(rowId = 12L, newNumber = 5))

        assertEquals(listOf(11L, 13L, 14L, 15L, 12L), rowIdsInOrder())
    }

    /** Новый ряд встаёт после последнего, а в пустой схеме становится первым. */
    @Test
    fun newRowIsLast() = runTest {
        db.patternDao().deleteRow(21L)

        listOf(PATTERN_ID, OTHER_PATTERN_ID).forEach {
            assertEquals(Result.Success(Unit), repository.addRow(PatternId.create(it)))
        }

        assertEquals(listOf(11L, 12L, 13L, 14L, 15L), rowIdsInOrder().dropLast(1))
        assertEquals(listOf(1), db.patternDao().getRowsForPattern(OTHER_PATTERN_ID).map { it.rowNumber })
    }

    /** После удаления нумерация без пропуска, другая схема не затронута. */
    @Test
    fun deletionClosesGap() = runTest {
        assertEquals(Result.Success(Unit), repository.deleteRow(PatternRowId.create(12L)))

        assertEquals(listOf(11L, 13L, 14L, 15L), rowIdsInOrder())
        assertEquals(4, db.patternDao().findRow(21L)?.rowNumber)
    }

    /** Код символа уникален на всю базу: чужой символ не переписывается. */
    @Test
    fun symbolCodeOfAnotherPatternIsNotOverwritten() = runTest {
        repository.addSymbol(customSymbol(OTHER_PATTERN_ID, "Чужой"))

        val duplicate = repository.addSymbol(customSymbol(PATTERN_ID, "Свой"))

        assertTrue(duplicate is Result.Error)
        assertEquals("Чужой", db.symbolDao().getAllSymbols().single { it.code == "C1" }.displayName)
    }

    private fun customSymbol(owner: Long, name: String) = Symbol(
        code = "C1",
        ownerPatternId = PatternId.create(owner),
        displayName = name,
        textGlyph = "c",
        category = SymbolCategory.CUSTOM
    )

    private companion object {
        const val PATTERN_ID = 1L
        const val OTHER_PATTERN_ID = 2L
    }
}
