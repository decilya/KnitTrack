package com.knittrack.app.data.repository

import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.PatternUuid
import com.knittrack.app.data.mapper.toDomain
import com.knittrack.app.domain.entity.Span
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.data.local.entity.PatternRepeatEntity
import com.knittrack.app.data.local.DatabaseCallback

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.data.local.AppDatabase
import com.knittrack.app.data.local.entity.PatternEntity
import com.knittrack.app.data.local.entity.PatternOperationEntity
import com.knittrack.app.data.local.entity.PatternRowEntity
import com.knittrack.app.data.local.entity.SymbolEntity
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Technique
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Round-trip агрегата через Room.
 *
 * `UnconfinedTestDispatcher`: без `advanceUntilIdle`, потому что операции БД
 * в тесте синхронные (`allowMainThreadQueries`).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PatternRepositoryImplRoomTest {

    /** Операции читаются на своём ряду. */
    @Test
    fun getPatternById_returnsOperationsOnTheirRow() = runTest(UnconfinedTestDispatcher()) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(DatabaseCallback)
            .build()
        try {
            db.symbolDao().upsertSymbols(
                listOf(
                    SymbolEntity(
                        code = "K",
                        displayName = "Лицевая",
                        textGlyph = "V",
                        category = "STANDARD"
                    )
                )
            )
            db.patternDao().insertPatternOrThrow(
                PatternEntity(
                    id = 1L,
                    name = "Схема",
                    technique = "KNITTING",
                    direction = "LTR",
                    isReversible = false,
                    uuid = "pattern-1"
                )
            )
            db.patternDao().insertRowsOrThrow(
                listOf(
                    PatternRowEntity(id = 10L, patternId = 1L, rowNumber = 1),
                    PatternRowEntity(id = 11L, patternId = 1L, rowNumber = 2)
                )
            )
            db.patternDao().upsertOperations(
                listOf(PatternOperationEntity(patternRowId = 10L, columnStart = 0, symbolCode = "K"))
            )
            val repository = PatternRepositoryImpl(
                db,
                db.patternDao(),
                db.symbolDao(),
                db.patternRepeatDao(),
                FakeTimeProvider()
            )

            val result = repository.getPatternById(PatternId.create(1L))

            assertTrue(result is Result.Success)
            val pattern = (result as Result.Success).data
            val row10 = pattern.content.rows.first { it.id.value == 10L }
            val row11 = pattern.content.rows.first { it.id.value == 11L }
            assertEquals(1, row10.operations.size)
            assertEquals(0, row10.operations[0].columnStart.value)
            assertEquals("K", row10.operations[0].symbol.code)
            assertTrue(row11.operations.isEmpty())
        } finally {
            db.close()
        }
    }

    /** Схема сохраняется вместе с пронумерованными рядами. */
    @Test
    fun addPattern_insertsPatternAndNumberedRows() = runTest(UnconfinedTestDispatcher()) {
        val db = openDb()
        try {
            val repository = repository(db)
            val result = repository.addPattern(newPattern(), RowCount.create(2))
            assertTrue(result is Result.Success)
            val id = (result as Result.Success).data
            val rows = db.patternDao().getRowsForPattern(id.value)
            assertEquals(listOf(1, 2), rows.map { it.rowNumber })
            assertTrue(rows.all { it.id != 0L })
        } finally {
            db.close()
        }
    }

    /** Сбой записи даёт ошибку базы данных. */
    @Test
    fun addPattern_writeFailure_returnsDatabaseError() = runTest(UnconfinedTestDispatcher()) {
        val db = openDb()
        try {
            val repository = repository(db)
            db.openHelper.writableDatabase.execSQL("DROP TABLE patterns")
            val result = repository.addPattern(newPattern(), RowCount.create(1))
            assertTrue(result.toString(), result is Result.Error)
            assertTrue((result as Result.Error).error is AppError.DatabaseError)
        } finally {
            db.close()
        }
    }

    /** Удаление операции убирает строку из базы. */
    @Test
    fun deleteOperation_realRoom_deletesRow() = runTest(UnconfinedTestDispatcher()) {
        val db = openDb()
        try {
            db.patternDao().insertPatternOrThrow(
                PatternEntity(
                    id = 1L,
                    name = "Схема",
                    technique = "KNITTING",
                    direction = "LTR",
                    isReversible = false,
                    uuid = "pattern-2"
                )
            )
            db.patternDao().insertRowsOrThrow(
                listOf(PatternRowEntity(id = 10L, patternId = 1L, rowNumber = 1))
            )
            db.patternDao().upsertOperations(
                listOf(PatternOperationEntity(patternRowId = 10L, columnStart = 3, symbolCode = "K"))
            )
            val result = repository(db).deleteOperation(
                PatternRowId.create(10L),
                ColumnStart.create(3)
            )
            assertTrue(result is Result.Success)
            assertTrue(db.patternDao().getAllOperations().isEmpty())
        } finally {
            db.close()
        }
    }

    /** Удаление отсутствующей операции даёт «не найдено». */
    @Test
    fun deleteOperation_realRoom_missing_returnsNotFoundError() = runTest(UnconfinedTestDispatcher()) {
        val db = openDb()
        try {
            val result = repository(db).deleteOperation(
                PatternRowId.create(10L),
                ColumnStart.create(0)
            )
            assertTrue(result is Result.Error)
            assertTrue((result as Result.Error).error is AppError.NotFoundError)
        } finally {
            db.close()
        }
    }

    /** Высота, цвет и раппорт операции переживают сохранение и чтение. */
    @Test
    fun addOperation_roundTripsRowSpanColorAndRepeat() = runTest(UnconfinedTestDispatcher()) {
        val db = openDb()
        try {
            val repository = repository(db)
            val id = (repository.addPattern(newPattern(), RowCount.create(2)) as Result.Success).data
            val symbol = SymbolEntity(code = "B", displayName = "Шишечка", textGlyph = "B", category = "STANDARD")
            db.symbolDao().upsertSymbols(listOf(symbol))
            db.patternRepeatDao().upsertRepeats(listOf(PatternRepeatEntity(id.value, "R1", 4, 2)))
            val rowId = PatternRowId.create(db.patternDao().getRowsForPattern(id.value).first().id)
            val saved = PatternOperation(
                patternRowId = rowId,
                columnStart = ColumnStart.create(1),
                symbol = symbol.toDomain(),
                colorHex = "#FF0000",
                columnSpanOverride = Span.create(2),
                rowSpanOverride = Span.create(2),
                repeatCode = "R1"
            )

            assertTrue(repository.addOperation(saved) is Result.Success)

            val loaded = (repository.getPatternById(id) as Result.Success).data
            assertEquals(listOf(saved), loaded.content.rows.first { it.id == rowId }.operations)
        } finally {
            db.close()
        }
    }

    private fun openDb(): AppDatabase {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(DatabaseCallback)
            .build()
    }

    private fun repository(db: AppDatabase): PatternRepositoryImpl = PatternRepositoryImpl(
        db,
        db.patternDao(),
        db.symbolDao(),
        db.patternRepeatDao(),
        FakeTimeProvider()
    )

    private fun newPattern(): Pattern = Pattern(
        id = PatternId.ZERO,
        name = PatternName.create("Новая"),
        reading = PatternReading(
            technique = Technique.KNITTING,
            direction = PatternDirection.LTR,
            isReversible = false
        ),
        uuid = PatternUuid.create("pattern-new")
    )
}
