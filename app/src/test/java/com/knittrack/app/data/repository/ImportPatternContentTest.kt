package com.knittrack.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.gson.Gson
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.data.local.AppDatabase
import com.knittrack.app.data.local.DatabaseCallback
import com.knittrack.app.data.local.entity.ProjectEntity
import com.knittrack.app.data.parser.GsonBackupParser
import com.knittrack.app.domain.entity.ColumnStart
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.PatternReading
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.PatternUuid
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.entity.SymbolCategory
import com.knittrack.app.domain.entity.Technique
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Что остаётся в схемах после импорта копии. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ImportPatternContentTest {

    private val phone = Device()
    private val otherPhone = Device()

    /** Закрывает базы. */
    @After
    fun tearDown() = listOf(phone, otherPhone).forEach { it.db.close() }

    /** Одинаковый код своих символов на двух устройствах: обе схемы открываются со своим значком. */
    @Test
    fun sameSymbolCodeKeepsBothCharts() = runTest(UnconfinedTestDispatcher()) {
        val local = phone.addPattern("local", rows = 1)
        phone.addStitch(local, row = 1, column = 0, phone.addSymbol(local, "a"))
        val foreign = otherPhone.addPattern("foreign", rows = 1)
        otherPhone.addStitch(foreign, row = 1, column = 0, otherPhone.addSymbol(foreign, "b"))

        phone.import(otherPhone.export())

        assertEquals(listOf(listOf("0:a")), phone.stitches("local"))
        assertEquals(listOf(listOf("0:b")), phone.stitches("foreign"))
    }

    /** Схема из копии заменяет свою целиком: петли, символы и ряды, появившиеся после копии, уходят. */
    @Test
    fun restoredChartEqualsTheCopy() = runTest(UnconfinedTestDispatcher()) {
        val old = otherPhone.addPattern("same", rows = 1)
        otherPhone.addStitch(old, row = 1, column = 2, otherPhone.addSymbol(old, "a"))
        val current = phone.addPattern("same", rows = 3)
        phone.addStitch(current, row = 1, column = 0, phone.addSymbol(current, "b"))
        phone.addStitch(current, row = 3, column = 0, phone.addSymbol(current, "c", code = "C"))
        val copy = otherPhone.export()

        repeat(2) { phone.import(copy) }

        assertEquals(listOf(listOf("2:a")), phone.stitches("same"))
        assertEquals(listOf("a"), phone.pattern("same").content.legend.filter { it.ownerPatternId != null }.map { it.textGlyph })
    }

    /** Проект, стоявший на ряду, которого в копии нет, остаётся со схемой, но без места в ней. */
    @Test
    fun projectOnRemovedRowLosesOnlyItsPlace() = runTest(UnconfinedTestDispatcher()) {
        otherPhone.addPattern("same", rows = 1)
        val current = phone.addPattern("same", rows = 2)
        phone.addProjectOnLastRow(current)

        phone.import(otherPhone.export())

        val project = phone.db.projectDao().getAllProjects().single().project
        assertEquals(Triple(current.value, null, 0), Triple(project.patternId, project.currentPatternRowId, project.currentStitch))
    }

    /** Телефон со своей базой. */
    private class Device {
        val db: AppDatabase =
            Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
                .allowMainThreadQueries()
                .addCallback(DatabaseCallback)
                .build()
        private val patterns = PatternRepositoryImpl(db, db.patternDao(), db.symbolDao(), db.patternRepeatDao(), FakeTimeProvider())
        private val backups = BackupRepositoryImpl(db, db.projectDao(), db.sessionDao(), UuidGenerator(), FakeTimeProvider())
        private val parser = GsonBackupParser(Gson())

        suspend fun addPattern(uuid: String, rows: Int): PatternId {
            val reading = PatternReading(Technique.KNITTING, PatternDirection.LTR, isReversible = false)
            val pattern = Pattern(PatternId.ZERO, PatternName.create(uuid), reading, uuid = PatternUuid.create(uuid))
            return (patterns.addPattern(pattern, RowCount.create(rows)) as Result.Success).data
        }

        suspend fun addSymbol(owner: PatternId, glyph: String, code: String = "X"): Symbol {
            val symbol = Symbol(code, owner, displayName = glyph, textGlyph = glyph, category = SymbolCategory.CUSTOM)
            assertEquals(Result.Success(Unit), patterns.addSymbol(symbol))
            return symbol
        }

        suspend fun addStitch(owner: PatternId, row: Int, column: Int, symbol: Symbol) {
            val rowId = db.patternDao().getRowsForPattern(owner.value).single { it.rowNumber == row }.id
            val stitch = PatternOperation(PatternRowId.create(rowId), ColumnStart.create(column), symbol)
            assertEquals(Result.Success(Unit), patterns.addOperation(stitch))
        }

        suspend fun addProjectOnLastRow(chart: PatternId) {
            val rowId = db.patternDao().getRowsForPattern(chart.value).last().id
            db.projectDao().insertProject(
                ProjectEntity(
                    name = "Шарф", category = "KNITTING", createdAt = 1L, updatedAt = 1L, totalTimeSeconds = 0L,
                    patternId = chart.value, currentPatternRowId = rowId, currentStitch = 2,
                    syncStatus = "PENDING", uuid = "project"
                )
            )
        }

        suspend fun export(): ByteArray {
            val file = ByteArrayOutputStream()
            val exporter = DataExporterImpl(backups, parser, FakeTimeProvider(), noBackupPreferences(), UnconfinedTestDispatcher())
            assertTrue(exporter.exportTo(file) is Result.Success)
            return file.toByteArray()
        }

        suspend fun import(copy: ByteArray) {
            val importer = DataImporterImpl(backups, parser, noBackupPreferences(), UnconfinedTestDispatcher())
            assertEquals(Result.Success(Unit), importer.importFrom(copy.inputStream()))
        }

        suspend fun pattern(uuid: String): Pattern {
            val id = db.patternDao().getAllPatterns().single { it.uuid == uuid }.id
            return (patterns.getPatternById(PatternId.create(id)) as Result.Success).data
        }

        /** Петли по рядам в виде «столбец:значок». */
        suspend fun stitches(uuid: String): List<List<String>> =
            pattern(uuid).content.rows.map { row -> row.operations.map { "${it.columnStart.value}:${it.symbol.textGlyph}" } }
    }
}
