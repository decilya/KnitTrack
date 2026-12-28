package com.knittrack.app.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.gson.Gson
import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.data.local.AppDatabase
import com.knittrack.app.data.local.DatabaseCallback
import com.knittrack.app.data.local.entity.ProjectEntity
import com.knittrack.app.data.parser.GsonBackupParser
import com.knittrack.app.domain.entity.CardNotes
import com.knittrack.app.domain.entity.CraftAmount
import com.knittrack.app.domain.entity.CraftCard
import com.knittrack.app.domain.entity.Fit
import com.knittrack.app.domain.entity.Gauge
import com.knittrack.app.domain.entity.HeelWidth
import com.knittrack.app.domain.entity.Materials
import com.knittrack.app.domain.entity.Measurement
import com.knittrack.app.domain.entity.MeasurementAxis
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.StitchMultiple
import com.knittrack.app.domain.entity.StretchPercent
import com.knittrack.app.domain.entity.Swatch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/** Карточка вещи на настоящей базе и в резервной копии. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CraftCardRoomTest {

    private val db = Room
        .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .addCallback(DatabaseCallback)
        .build()
    private val cards = CraftCardRepositoryImpl(db.craftCardDao())
    private val backup = BackupRepositoryImpl(db, db.projectDao(), db.sessionDao(), UuidGenerator(), FakeTimeProvider())
    private val socks = ProjectId.create(1L)
    private val card = CraftCard(
        notes = CardNotes("Илья", "42", "Пятка классическая"),
        materials = Materials("Слонимская", "300 м", "серый", "4 и 3,5"),
        swatch = Swatch(CraftAmount.create(1.0), Gauge(CraftAmount.create(2.0), CraftAmount.create(3.0)), Gauge()),
        fit = Fit(StretchPercent.create(7.0), StitchMultiple.create(4), HeelWidth.MEDIUM),
        measurements = listOf(
            Measurement("Обхват ноги", MeasurementAxis.WIDTH, CraftAmount.create(30.0)),
            Measurement("Длина стопы", MeasurementAxis.LENGTH, null)
        )
    )

    /** Проект без карточки. */
    @Before
    fun addProject() = runTest(UnconfinedTestDispatcher()) {
        db.projectDao().insertProject(
            ProjectEntity(
                id = socks.value, name = "Носки", category = "KNITTING", createdAt = 5L, updatedAt = 0L,
                totalTimeSeconds = 0L, syncStatus = "PENDING", uuid = "project-1"
            )
        )
    }

    /** Закрывает базу. */
    @After
    fun close() = db.close()

    private suspend fun saved(): CraftCard = (cards.getCard(socks) as Result.Success).data

    private suspend fun export(): ByteArray {
        val bytes = ByteArrayOutputStream()
        val exporter = DataExporterImpl(
            backup, GsonBackupParser(Gson()), FakeTimeProvider(),
            noBackupPreferences(), UnconfinedTestDispatcher()
        )
        assertTrue(exporter.exportTo(bytes) is Result.Success)
        return bytes.toByteArray()
    }

    private suspend fun import(json: ByteArray) {
        val importer = DataImporterImpl(
            backup, GsonBackupParser(Gson()), noBackupPreferences(), UnconfinedTestDispatcher()
        )
        assertTrue(importer.importFrom(ByteArrayInputStream(json)) is Result.Success)
    }

    /** Незаполненная карточка пуста; сохранённая читается такой же, повторное сохранение её заменяет. */
    @Test
    fun cardIsReplaced() = runTest(UnconfinedTestDispatcher()) {
        assertEquals(CraftCard(), saved())

        cards.saveCard(socks, card)
        assertEquals(card, saved())

        val shorter = card.copy(measurements = card.measurements.take(1))
        cards.saveCard(socks, shorter)
        assertEquals(shorter, saved())
    }

    /** Карточка уходит вместе с проектом, а для удалённого проекта не создаётся. */
    @Test
    fun cardBelongsToProject() = runTest(UnconfinedTestDispatcher()) {
        cards.saveCard(socks, card)
        db.projectDao().deleteProjectById(socks.value)

        assertEquals(CraftCard(), saved())
        val error = (cards.saveCard(socks, card) as Result.Error).error
        assertTrue("$error", error is AppError.NotFoundError)
    }

    /** Копия возвращает карточку, даже если у проекта теперь другой номер. */
    @Test
    fun cardIsRestoredFromBackup() = runTest(UnconfinedTestDispatcher()) {
        cards.saveCard(socks, card)
        val copy = export()
        val project = db.projectDao().getAllProjects().single()
        db.projectDao().deleteProjectById(socks.value)
        db.projectDao().insertProject(
            ProjectEntity(
                id = socks.value, name = "Чужой", category = "OTHER", createdAt = 9L, updatedAt = 0L,
                totalTimeSeconds = 0L, syncStatus = "PENDING", uuid = "project-2"
            )
        )

        import(copy)

        val restored = db.projectDao().getAllProjects().map { it.project }.single { it.uuid == project.project.uuid }
        assertEquals(Result.Success(card), cards.getCard(ProjectId.create(restored.id)))
        assertEquals(CraftCard(), saved())
    }

    /** Копия 1.4 о карточках не знает и не стирает их. */
    @Test
    fun oldBackupKeepsCard() = runTest(UnconfinedTestDispatcher()) {
        cards.saveCard(socks, card)
        val old = String(export()).replace("\"1.6\"", "\"1.4\"").replace("craftCards", "unknown")

        import(old.toByteArray())

        assertEquals(card, saved())
    }
}
