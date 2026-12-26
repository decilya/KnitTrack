package com.knittrack.app.presentation.feature_add_project

import io.mockk.every
import kotlinx.coroutines.flow.flowOf
import com.knittrack.app.domain.model.PatternSummary
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.service.GetAllPatternSummariesService
import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.service.AddProjectService
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * Guard `isSaving` в [AddProjectViewModel]: повторный SaveProject не создаёт второй проект.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AddProjectViewModelTest : BaseTest() {

    private val addProjectService: AddProjectService = mockk()
    private val patterns = listOf(PatternSummary(PatternId.create(4L), PatternName.create("Рис")))
    private val getPatterns: GetAllPatternSummariesService = mockk {
        every { this@mockk.invoke(Unit) } returns flowOf(Result.Success(patterns))
    }
    private lateinit var viewModel: AddProjectViewModel

    /** Собирает ViewModel с тестовыми зависимостями. */
    @Before
    fun createViewModel() {
        viewModel = AddProjectViewModel(addProjectService, getPatterns)
    }

    private fun fillValidForm() {
        viewModel.onIntent(AddProjectContract.Intent.UpdateName("Шарф"))
        viewModel.onIntent(AddProjectContract.Intent.SelectCategory(Category.KNITTING))
    }

    /**
     * Один SaveProject вызывает сервис ровно один раз и снимает isSaving.
     */
    @Test
    fun saveProject_singleTap_callsService() = runTest {
        coEvery { addProjectService(any()) } returns Result.Success(ProjectId.create(1L))
        fillValidForm()

        viewModel.onIntent(AddProjectContract.Intent.SaveProject)
        advanceUntilIdle()

        coVerify(exactly = 1) { addProjectService(any()) }
        assertEquals(false, viewModel.state.value.isSaving)
    }

    /**
     * Второй SaveProject, пока первый ещё не закончился, сервис не вызывает.
     */
    @Test
    fun saveProject_doubleTap_secondIgnored() = runTest {
        coEvery { addProjectService(any()) } coAnswers {
            delay(100)
            Result.Success(ProjectId.create(1L))
        }
        fillValidForm()

        viewModel.onIntent(AddProjectContract.Intent.SaveProject)
        viewModel.onIntent(AddProjectContract.Intent.SaveProject)
        advanceUntilIdle()

        coVerify(exactly = 1) { addProjectService(any()) }
        assertEquals(false, viewModel.state.value.isSaving)
    }

    /** Схемы доступны для выбора, а выбранная уходит в сервис. */
    @Test
    fun saveProject_passesChosenPattern() = runTest {
        coEvery { addProjectService(any()) } returns Result.Success(ProjectId.create(1L))
        fillValidForm()
        advanceUntilIdle()
        assertEquals(patterns, viewModel.state.value.patterns)

        viewModel.onIntent(AddProjectContract.Intent.SelectPattern(patterns.single().id))
        viewModel.onIntent(AddProjectContract.Intent.SaveProject)
        advanceUntilIdle()

        coVerify(exactly = 1) { addProjectService(match { it.patternId == patterns.single().id }) }
    }
}
