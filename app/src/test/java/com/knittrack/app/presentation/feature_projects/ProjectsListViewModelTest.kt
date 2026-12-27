package com.knittrack.app.presentation.feature_projects

import com.knittrack.app.R
import com.knittrack.app.core.base.CoroutineTestRule
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.KnittingProgress
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.ProjectTotals
import com.knittrack.app.domain.entity.RecordMetadata
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.model.PatternSummary
import com.knittrack.app.domain.service.AttachPatternParams
import com.knittrack.app.domain.service.AttachPatternService
import com.knittrack.app.domain.service.CountProjectSessionsService
import com.knittrack.app.domain.service.DeleteProjectService
import com.knittrack.app.domain.service.GetAllPatternSummariesService
import com.knittrack.app.domain.service.GetAllProjectsService
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** Список проектов: загрузка, привязка схемы и удаление. */
@OptIn(ExperimentalCoroutinesApi::class)
class ProjectsListViewModelTest {

    /** Главный диспетчер без очереди: init отрабатывает до первой проверки. */
    @get:Rule
    val coroutineRule = CoroutineTestRule(UnconfinedTestDispatcher())

    private val failure = Result.Error(AppError.UnknownError(IllegalStateException("db")))
    private val scarf = Project(
        id = ProjectId.create(1L), name = ProjectName.create("Шарф"), category = Category.KNITTING,
        metadata = RecordMetadata(createdAt = 0L, updatedAt = 0L, syncStatus = SyncStatus.SYNCED),
        progress = KnittingProgress(patternId = PatternId.create(7L)),
        totals = ProjectTotals(rows = RowCount.create(50), targetRows = RowCount.create(120))
    )

    private val getProjects: GetAllProjectsService = mockk()
    private val getPatterns: GetAllPatternSummariesService = mockk {
        every { this@mockk.invoke(Unit) } returns
            flowOf(Result.Success(listOf(PatternSummary(PatternId.create(7L), PatternName.create("Рис")))))
    }
    private val attachPattern: AttachPatternService = mockk()
    private val countSessions: CountProjectSessionsService = mockk()
    private val deleteProject: DeleteProjectService = mockk()

    private fun viewModel() = ProjectsListViewModel(getProjects, getPatterns, attachPattern, countSessions, deleteProject)

    /** В карточке видны схема, ряды и цель; без схемы и цели их просто нет. */
    @Test
    fun projectsAreShownWithPatternAndTarget() = runTest {
        val plain = scarf.copy(
            id = ProjectId.create(2L), progress = KnittingProgress(), totals = ProjectTotals(rows = RowCount.create(30))
        )
        every { getProjects(Unit) } returns flowOf(Result.Success(listOf(scarf, plain)))

        val shown = ProjectsContract.ProjectUiModel(
            id = 1L, name = scarf.name, categoryRes = R.string.category_knitting,
            totalRows = 50, targetRowCount = 120, patternId = 7L, patternName = "Рис"
        )
        assertEquals(
            listOf(shown, shown.copy(id = 2L, totalRows = 30, targetRowCount = null, patternId = null, patternName = null)),
            viewModel().state.value.projects
        )
    }

    /** Ошибка загрузки показана, «Повторить» её убирает и загружает проекты. */
    @Test
    fun retryRecoversFromError() = runTest {
        every { getProjects(Unit) } returnsMany listOf(flowOf(failure), flowOf(Result.Success(listOf(scarf))))
        val viewModel = viewModel()
        assertEquals(R.string.error_load_projects, viewModel.state.value.errorRes)
        assertEquals(false, viewModel.state.value.isLoading)

        viewModel.onAction(ProjectsContract.Action.Retry)

        assertNull(viewModel.state.value.errorRes)
        assertEquals(1, viewModel.state.value.projects.size)
    }

    /** Повтор не оставляет вторую подписку на базу. */
    @Test
    fun retryReplacesSubscription() = runTest {
        val source = MutableSharedFlow<Result<List<Project>>>()
        every { getProjects(Unit) } returns source
        val viewModel = viewModel()

        viewModel.onAction(ProjectsContract.Action.Retry)

        assertEquals(1, source.subscriptionCount.value)
    }

    /** Поток восстановился сам — сообщение об ошибке уходит без нажатия «Повторить». */
    @Test
    fun successAfterErrorClearsMessage() = runTest {
        every { getProjects(Unit) } returns flowOf(
            failure,
            Result.Success(emptyList())
        )

        val viewModel = viewModel()

        assertNull(viewModel.state.value.errorRes)
    }

    /** Сбой чтения схем не прячет проекты. */
    @Test
    fun patternsErrorKeepsProjects() = runTest {
        every { getPatterns(Unit) } returns flowOf(failure)
        every { getProjects(Unit) } returns flowOf(Result.Success(listOf(scarf)))

        val viewModel = viewModel()

        assertEquals(scarf.name, viewModel.state.value.projects.single().name)
        assertNull(viewModel.state.value.errorRes)
    }

    /** Выбор схемы уходит в сервис, а его ошибка показывается пользователю. */
    @Test
    fun attachFailureIsReported() = runTest {
        val params = AttachPatternParams(ProjectId.create(4L), PatternId.create(7L))
        every { getProjects(Unit) } returns flowOf(Result.Success(emptyList()))
        coEvery { attachPattern(params) } returns failure
        val viewModel = viewModel()

        viewModel.onAction(ProjectsContract.Action.AttachPattern(params.projectId, params.patternId))

        assertEquals(ProjectsContract.Effect.ShowError(R.string.error_attach_pattern), viewModel.effect.first())
    }

    /** Удаление идёт только после вопроса с числом теряемых сессий и только один раз. */
    @Test
    fun deletionIsConfirmedOnce() = runTest {
        val project = ProjectsContract.ProjectUiModel(4L, ProjectName.create("Шарф"), categoryRes = R.string.category_knitting)
        every { getProjects(Unit) } returns flowOf(Result.Success(emptyList()))
        coEvery { countSessions(ProjectId.create(4L)) } returns Result.Success(3)
        coEvery { deleteProject(any()) } returns Result.Success(Unit)
        val viewModel = viewModel()

        viewModel.onAction(ProjectsContract.Action.ConfirmDeletion)
        viewModel.onAction(ProjectsContract.Action.RequestDeletion(project))
        assertEquals(ProjectsContract.ProjectDeletion(project, 3), viewModel.state.value.deletion)

        repeat(2) { viewModel.onAction(ProjectsContract.Action.ConfirmDeletion) }

        coVerify(exactly = 1) { deleteProject(ProjectId.create(4L)) }
        assertNull(viewModel.state.value.deletion)
    }
}
