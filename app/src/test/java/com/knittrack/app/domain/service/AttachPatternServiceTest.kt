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
import com.knittrack.app.domain.repository.ProjectRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Тесты [AttachPatternService]: смена схемы, повторный выбор той же и отсутствующий проект. */
@OptIn(ExperimentalCoroutinesApi::class)
class AttachPatternServiceTest {

    private val projectId = ProjectId.create(1L)
    private val attached = PatternId.create(5L)
    private val repository: ProjectRepository = mockk()
    private val service = AttachPatternService(repository, UnconfinedTestDispatcher())

    private val project = Project(
        id = projectId,
        name = ProjectName.create("Шарф"),
        category = Category.KNITTING,
        metadata = RecordMetadata(createdAt = 0L, updatedAt = 0L, syncStatus = SyncStatus.PENDING),
        progress = KnittingProgress(patternId = attached, currentPatternRowId = PatternRowId.create(9L))
    )

    /** Другая схема записывается в проект. */
    @Test
    fun attachesAnotherPattern() = runTest {
        val another = PatternId.create(6L)
        coEvery { repository.getProjectById(projectId) } returns Result.Success(project)
        coEvery { repository.attachPattern(projectId, another) } returns Result.Success(Unit)

        val result = service(AttachPatternParams(projectId, another))

        assertEquals(Result.Success(Unit), result)
        coVerify(exactly = 1) { repository.attachPattern(projectId, another) }
    }

    /** Повторный выбор той же схемы не сбрасывает ряд: запись не выполняется. */
    @Test
    fun keepsProgressWhenSamePatternIsChosen() = runTest {
        coEvery { repository.getProjectById(projectId) } returns Result.Success(project)

        val result = service(AttachPatternParams(projectId, attached))

        assertEquals(Result.Success(Unit), result)
        coVerify(exactly = 0) { repository.attachPattern(any(), any()) }
    }

    /** Ошибка чтения проекта доходит до экрана без изменений. */
    @Test
    fun returnsErrorOfMissingProject() = runTest {
        val missing = Result.Error(AppError.NotFoundError(ErrorCode.PROJECT_NOT_FOUND, "id=1"))
        coEvery { repository.getProjectById(projectId) } returns missing

        assertEquals(missing, service(AttachPatternParams(projectId, null)))
    }
}
