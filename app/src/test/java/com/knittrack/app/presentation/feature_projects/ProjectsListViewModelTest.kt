package com.knittrack.app.presentation.feature_projects

import com.knittrack.app.R
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.Duration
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
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * Юнит-тесты для [ProjectsListViewModel].
 *
 * Проверяют загрузку проектов из [GetAllProjectsService] и корректный маппинг
 * Domain-сущностей [Project] в UI-модели [ProjectsContract.ProjectUiModel]
 * с ресурсом названия категории. Domain-модель использует VO
 * [ProjectName] и [Duration], UI-модель — примитивы.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProjectsListViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var getAllProjectsService: GetAllProjectsService
    private lateinit var viewModel: ProjectsListViewModel
    private val attachPattern: AttachPatternService = mockk()
    private val countSessions: CountProjectSessionsService = mockk()
    private val deleteProject: DeleteProjectService = mockk()
    private val getPatterns: GetAllPatternSummariesService = mockk {
        every { this@mockk.invoke(Unit) } returns
            flowOf(Result.Success(listOf(PatternSummary(PatternId.create(7L), PatternName.create("Рис")))))
    }

    /** Готовит диспетчер и моки. */
    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        getAllProjectsService = mockk()
    }

    /** Возвращает главный диспетчер. */
    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /**
     * Проверяет, что init загружает проекты и маппит их в UI-модели
     * с ресурсом названия категории.
     */
    @Test
    fun init_loadsProjectsAndMapsToUiModels() = runTest {
        // Arrange: один доменный проект и его ожидаемое отображение в UI
        val mockProject = Project(
            id = ProjectId.create(1L),
            name = ProjectName.create("Тестовый проект"),
            category = Category.KNITTING,
            metadata = RecordMetadata(
                createdAt = 0L,
                updatedAt = 0L,
                syncStatus = SyncStatus.SYNCED
            ),
            totals = ProjectTotals(
                time = Duration.ZERO,
                rows = RowCount.create(50),
                targetRows = RowCount.create(120)
            )
        )
        val expectedUiModel = ProjectsContract.ProjectUiModel(
            id = 1L,
            name = ProjectName.create("Тестовый проект"),
            categoryRes = R.string.category_knitting,
            totalRows = 50,
            targetRowCount = 120
        )

        coEvery { getAllProjectsService(Unit) } returns flowOf(Result.Success(listOf(mockProject)))

        // Act
        viewModel = ProjectsListViewModel(getAllProjectsService, getPatterns, attachPattern, countSessions, deleteProject)

        // Assert: State.projects — список UI-моделей, а не доменных сущностей
        val state = viewModel.state.value
        assertEquals(listOf(expectedUiModel), state.projects)
    }

    /**
     * Проверяет, что при ошибке сервиса State получает errorRes
     * и isLoading снимается.
     */
    @Test
    fun loadProjects_setsErrorResWhenServiceReturnsError() = runTest {
        val cause = RuntimeException("test db error")
        coEvery { getAllProjectsService(Unit) } returns
            flowOf(Result.Error(AppError.UnknownError(cause)))

        viewModel = ProjectsListViewModel(getAllProjectsService, getPatterns, attachPattern, countSessions, deleteProject)

        val state = viewModel.state.value
        assertEquals(R.string.error_load_projects, state.errorRes)
        assertEquals(false, state.isLoading)
        assertEquals(emptyList<ProjectsContract.ProjectUiModel>(), state.projects)
    }

    /**
     * Проверяет, что retry сбрасывает errorRes и перезагружает проекты.
     */
    @Test
    fun retry_clearsErrorResAndReloadsProjects() = runTest {
        val cause = RuntimeException("test error")
        coEvery { getAllProjectsService(Unit) } returns
            flowOf(Result.Error(AppError.UnknownError(cause)))

        viewModel = ProjectsListViewModel(getAllProjectsService, getPatterns, attachPattern, countSessions, deleteProject)
        assertEquals(R.string.error_load_projects, viewModel.state.value.errorRes)

        // Следующий вызов вернёт успех
        val mockProject = Project(
            id = ProjectId.create(2L),
            name = ProjectName.create("После retry"),
            category = Category.KNITTING,
            metadata = RecordMetadata(
                createdAt = 0L,
                updatedAt = 0L,
                syncStatus = SyncStatus.SYNCED
            ),
            totals = ProjectTotals(
                time = Duration.ZERO
            )
        )
        coEvery { getAllProjectsService(Unit) } returns
            flowOf(Result.Success(listOf(mockProject)))

        viewModel.onAction(ProjectsContract.Action.Retry)

        val state = viewModel.state.value
        assertNull(state.errorRes)
        assertEquals(1, state.projects.size)
        coVerify(atLeast = 2) { getAllProjectsService(Unit) }
    }

    /** Проект без цели отображается с пустой целью. */
    @Test
    fun init_mapsNullTargetRowCountForProjectsWithoutTarget() = runTest {
        val mockProject = Project(
            id = ProjectId.create(3L),
            name = ProjectName.create("Без цели"),
            category = Category.KNITTING,
            metadata = RecordMetadata(
                createdAt = 0L,
                updatedAt = 0L,
                syncStatus = SyncStatus.SYNCED
            ),
            totals = ProjectTotals(
                time = Duration.ZERO,
                rows = RowCount.create(30),
                targetRows = null
            )
        )
        coEvery { getAllProjectsService(Unit) } returns flowOf(Result.Success(listOf(mockProject)))

        viewModel = ProjectsListViewModel(getAllProjectsService, getPatterns, attachPattern, countSessions, deleteProject)

        val uiModel = viewModel.state.value.projects.single()
        assertEquals(30, uiModel.totalRows)
        assertNull(uiModel.targetRowCount)
    }

    /**
     * Повторный Retry не оставляет второй collect: предыдущий Job отменён.
     */
    @Test
    fun retry_twice_doesNotDuplicateCollect() = runTest {
        val activeCollectors = AtomicInteger(0)
        coEvery { getAllProjectsService(Unit) } returns callbackFlow {
            activeCollectors.incrementAndGet()
            awaitClose { activeCollectors.decrementAndGet() }
        }

        viewModel = ProjectsListViewModel(getAllProjectsService, getPatterns, attachPattern, countSessions, deleteProject)
        advanceUntilIdle()
        assertEquals(1, activeCollectors.get())

        viewModel.onAction(ProjectsContract.Action.Retry)
        advanceUntilIdle()
        assertEquals(1, activeCollectors.get())
    }

    /** Привязанная схема видна в карточке по id и названию. */
    @Test
    fun init_mapsAttachedPattern() = runTest {
        val mockProject = Project(
            id = ProjectId.create(4L),
            name = ProjectName.create("Со схемой"),
            category = Category.KNITTING,
            metadata = RecordMetadata(
                createdAt = 0L,
                updatedAt = 0L,
                syncStatus = SyncStatus.SYNCED
            ),
            progress = KnittingProgress(
                patternId = PatternId.create(7L)
            ),
            totals = ProjectTotals(
                time = Duration.ZERO
            )
        )
        coEvery { getAllProjectsService(Unit) } returns flowOf(Result.Success(listOf(mockProject)))

        viewModel = ProjectsListViewModel(getAllProjectsService, getPatterns, attachPattern, countSessions, deleteProject)

        val uiModel = viewModel.state.value.projects.single()
        assertEquals(7L, uiModel.patternId)
        assertEquals("Рис", uiModel.patternName)
    }

    /** Поток восстановился сам — сообщение об ошибке уходит без нажатия «Повторить». */
    @Test
    fun successAfterErrorClearsMessage() = runTest {
        coEvery { getAllProjectsService(Unit) } returns flowOf(
            Result.Error(AppError.UnknownError(RuntimeException("db"))),
            Result.Success(emptyList())
        )

        viewModel = ProjectsListViewModel(getAllProjectsService, getPatterns, attachPattern, countSessions, deleteProject)

        assertNull(viewModel.state.value.errorRes)
    }

    /** Сбой чтения схем не прячет проекты. */
    @Test
    fun patternsErrorKeepsProjects() = runTest {
        val project = Project(
            id = ProjectId.create(5L),
            name = ProjectName.create("Шапка"),
            category = Category.KNITTING,
            metadata = RecordMetadata(createdAt = 0L, updatedAt = 0L, syncStatus = SyncStatus.SYNCED)
        )
        every { getPatterns(Unit) } returns flowOf(Result.Error(AppError.UnknownError(RuntimeException("db"))))
        coEvery { getAllProjectsService(Unit) } returns flowOf(Result.Success(listOf(project)))

        viewModel = ProjectsListViewModel(getAllProjectsService, getPatterns, attachPattern, countSessions, deleteProject)

        assertEquals(ProjectName.create("Шапка"), viewModel.state.value.projects.single().name)
        assertNull(viewModel.state.value.errorRes)
    }

    /** Выбор схемы уходит в сервис, а его ошибка показывается пользователю. */
    @Test
    fun attachPattern_reportsError() = runTest {
        val params = AttachPatternParams(ProjectId.create(4L), PatternId.create(7L))
        coEvery { getAllProjectsService(Unit) } returns flowOf(Result.Success(emptyList()))
        coEvery { attachPattern(params) } returns Result.Error(AppError.UnknownError(RuntimeException("db")))
        viewModel = ProjectsListViewModel(getAllProjectsService, getPatterns, attachPattern, countSessions, deleteProject)

        viewModel.onAction(ProjectsContract.Action.AttachPattern(params.projectId, params.patternId))

        assertEquals(ProjectsContract.Effect.ShowError(R.string.error_attach_pattern), viewModel.effect.first())
    }

    /** Удаление идёт только после вопроса с числом теряемых сессий и только один раз. */
    @Test
    fun deletionIsConfirmedOnce() = runTest {
        val project = ProjectsContract.ProjectUiModel(4L, ProjectName.create("Шарф"), categoryRes = R.string.category_knitting)
        every { getAllProjectsService(Unit) } returns flowOf(Result.Success(emptyList()))
        coEvery { countSessions(ProjectId.create(4L)) } returns Result.Success(3)
        coEvery { deleteProject(any()) } returns Result.Success(Unit)
        viewModel = ProjectsListViewModel(getAllProjectsService, getPatterns, attachPattern, countSessions, deleteProject)

        viewModel.onAction(ProjectsContract.Action.ConfirmDeletion)
        viewModel.onAction(ProjectsContract.Action.RequestDeletion(project))
        assertEquals(ProjectsContract.ProjectDeletion(project, 3), viewModel.state.value.deletion)

        repeat(2) { viewModel.onAction(ProjectsContract.Action.ConfirmDeletion) }

        coVerify(exactly = 1) { deleteProject(ProjectId.create(4L)) }
        assertNull(viewModel.state.value.deletion)
    }
}
