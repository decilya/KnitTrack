package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.RowRepeat
import com.knittrack.app.domain.repository.ProjectRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Как число рядов делится между сохранёнными и идущей сессией. */
class SetProjectRowsUseCaseTest : BaseTest() {

    private val repository = mockk<ProjectRepository>()
    private val setRows = SetProjectRowsUseCase(repository, coroutineRule.testDispatcher)
    private val id = ProjectId.create(1L)
    private val repeat = RowRepeat.create(6)

    /** Сессия сохраняет свои ряды, пока их не больше, чем связано всего. */
    @Test
    fun sessionYieldsOnlyWhenTotalIsSmaller() = runTest {
        val saved = mutableListOf<RowCount>()
        coEvery { repository.setRows(id, capture(saved), repeat) } returns Result.Success(Unit)

        val left = listOf(47, 5, 3, 0).map { total ->
            setRows(SetProjectRowsParams(id, RowCount.create(total), RowCount.create(5), repeat))
        }

        assertEquals(listOf(5, 5, 3, 0).map { Result.Success(RowCount.create(it)) }, left)
        assertEquals(listOf(42, 0, 0, 0).map(RowCount::create), saved)
    }
}
