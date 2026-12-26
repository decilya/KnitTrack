package com.knittrack.app.domain.service

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.KnittingProgress
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.RecordMetadata
import com.knittrack.app.domain.entity.StitchCount
import com.knittrack.app.domain.repository.ProjectRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Петли считаются от сохранённого значения. */
class UpdateStitchUseCaseTest {

    private val saved = mutableListOf<Int>()
    private val repository = mockk<ProjectRepository>()
    private val updateStitch = UpdateStitchUseCase(repository, Dispatchers.Unconfined)

    private suspend fun change(stitches: Int, delta: Int, row: Long? = 7L): Result<Unit> {
        val project = Project(
            id = ProjectId.create(1L),
            name = ProjectName.create("Шарф"),
            category = Category.KNITTING,
            metadata = RecordMetadata(createdAt = 0L, updatedAt = 0L, syncStatus = SyncStatus.PENDING),
            progress = KnittingProgress(
                patternId = PatternId.create(2L),
                currentPatternRowId = row?.let(PatternRowId::create),
                currentStitch = StitchCount.create(stitches)
            )
        )
        coEvery { repository.getProjectById(project.id) } returns Result.Success(project)
        coEvery { repository.updateProjectProgress(any(), any(), any()) } answers {
            saved += thirdArg<StitchCount>().value
            Result.Success(Unit)
        }
        return updateStitch(UpdateStitchParams(project.id, delta))
    }

    /** Прибавка и убавка идут от того, что в базе, но не ниже нуля. */
    @Test
    fun changesSavedValue() = runTest {
        change(stitches = 4, delta = 1)
        change(stitches = 4, delta = -1)
        change(stitches = 0, delta = -1)

        assertEquals(listOf(5, 3, 0), saved)
    }

    /** Без ряда считать нечего: в базе ничего не меняется. */
    @Test
    fun rowIsRequired() = runTest {
        val result = change(stitches = 0, delta = 1, row = null)

        assertEquals(Result.Error(AppError.ValidationError(ErrorCode.STITCH_WITHOUT_ROW)), result)
        assertEquals(emptyList<Int>(), saved)
    }
}
