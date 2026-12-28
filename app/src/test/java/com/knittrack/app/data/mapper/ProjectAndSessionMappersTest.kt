package com.knittrack.app.data.mapper

import com.knittrack.app.data.local.entity.ProjectWithCurrentRowNumber
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.KnittingProgress
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.ProjectTotals
import com.knittrack.app.domain.entity.ProjectUuid
import com.knittrack.app.domain.entity.RecordMetadata
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.RowRepeat
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.entity.SessionId
import com.knittrack.app.domain.entity.SessionUuid
import com.knittrack.app.domain.entity.StitchCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Проекты и сессии на пути в базу, в бэкап и обратно. */
class ProjectAndSessionMappersTest {

    /** Каждое поле отличается от значения по умолчанию: потерянное поле видно сразу. */
    private val project = Project(
        id = ProjectId.create(42L),
        name = ProjectName.create("Макраме-панно"),
        category = Category.MACRAME,
        metadata = RecordMetadata(createdAt = 111L, updatedAt = 222L, syncStatus = SyncStatus.SYNCED),
        progress = KnittingProgress(
            patternId = PatternId.create(7L),
            currentPatternRowId = PatternRowId.create(8L),
            currentStitch = StitchCount.create(9)
        ),
        totals = ProjectTotals(
            time = Duration.create(333L), rows = RowCount.create(44), targetRows = RowCount.create(55),
            rowCorrection = -3, repeat = RowRepeat.createOrNull(6)
        ),
        uuid = ProjectUuid.createOrNull("project-uuid")
    )

    private val session = Session(
        id = SessionId.create(99L), projectId = ProjectId.create(77L),
        startTimestamp = 1_000L, endTimestamp = 6_000L,
        durationSeconds = Duration.create(5L), rowCount = RowCount.create(42),
        updatedAt = 7_000L, syncStatus = SyncStatus.SYNCED, uuid = SessionUuid.createOrNull("session-uuid")
    )

    /** База и бэкап возвращают проект и сессию без потерь; номер ряда база считает по схеме. */
    @Test
    fun nothingIsLostOnTheWay() {
        val numbered = project.copy(progress = project.progress.copy(currentRowNumber = RowCount.create(12)))

        assertEquals("проект, база", numbered, ProjectWithCurrentRowNumber(project.toEntity(), 12).toDomain())
        assertEquals("проект, бэкап", project, project.toDto().toDomain())
        assertEquals("сессия, база", session, session.toEntity().toDomain())
        assertEquals("сессия, бэкап", session, session.toDto().toDomain())
    }

    /** Запись без ключа не сохраняется: подставленный случайный сделал бы из неё другую запись. */
    @Test
    fun recordWithoutKeyIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { project.copy(uuid = null).toEntity() }
        assertThrows(IllegalArgumentException::class.java) { session.copy(uuid = null).toEntity() }
    }

    /** Испорченные значения заменяются безопасными: одна запись не срывает чтение всех. */
    @Test
    fun brokenValuesAreReplaced() {
        val broken = project.toDto()
            .copy(name = " ", category = "NEW", totalTimeSeconds = -1L, totalRows = -1, syncStatus = "?").toDomain()

        assertEquals(ProjectName.DEFAULT, broken.name)
        assertEquals(Category.OTHER, broken.category)
        assertEquals(Duration.ZERO, broken.totals.time)
        assertEquals(RowCount.ZERO, broken.totals.rows)
        assertEquals(SyncStatus.PENDING, broken.metadata.syncStatus)
    }

    /** Из старого бэкапа без рядов уходит только привязка: петля без ряда не прошла бы триггер базы. */
    @Test
    fun oldBackupLosesOnlyPatternLink() {
        assertEquals(project.copy(progress = KnittingProgress()), project.toDto().withoutPatternLink().toDomain())
    }
}
