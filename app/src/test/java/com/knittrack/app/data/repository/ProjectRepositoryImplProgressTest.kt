package com.knittrack.app.data.repository

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.FakeTimeProvider
import com.knittrack.app.core.common.Result
import com.knittrack.app.data.local.ProjectDao
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.StitchCount
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.SQLException

/** Обновление прогресса проекта в репозитории. */
class ProjectRepositoryImplProgressTest {

    private val projectDao: ProjectDao = mockk()
    private val timeProvider = FakeTimeProvider()
    private val repository = ProjectRepositoryImpl(projectDao, timeProvider)

    /** Одна обновлённая строка — успех. */
    @Test
    fun updateProjectProgress_rows1_success() = runTest {
        coEvery { projectDao.updateProjectProgress(any(), any(), any(), any(), any()) } returns 1

        val result = repository.updateProjectProgress(
            projectId = ProjectId.create(1L),
            currentPatternRowId = PatternRowId.create(10L),
            currentStitch = StitchCount.ZERO
        )

        assertTrue(result is Result.Success)
        coVerify { projectDao.updateProjectProgress(any(), any(), any(), any(), any()) }
    }

    /** Ноль обновлённых строк даёт «не найдено». */
    @Test
    fun updateProjectProgress_rows0_notFoundError() = runTest {
        coEvery { projectDao.updateProjectProgress(any(), any(), any(), any(), any()) } returns 0

        val result = repository.updateProjectProgress(
            projectId = ProjectId.create(99L),
            currentPatternRowId = null,
            currentStitch = StitchCount.ZERO
        )

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.NotFoundError)
    }

    /** SQLException даёт ошибку базы данных. */
    @Test
    fun updateProjectProgress_sqlException_databaseError() = runTest {
        coEvery { projectDao.updateProjectProgress(any(), any(), any(), any(), any()) } throws SQLException("boom")

        val result = repository.updateProjectProgress(
            projectId = ProjectId.create(1L),
            currentPatternRowId = null,
            currentStitch = StitchCount.ZERO
        )

        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.DatabaseError)
    }
}
