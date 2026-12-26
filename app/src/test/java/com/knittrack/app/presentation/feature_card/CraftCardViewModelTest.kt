package com.knittrack.app.presentation.feature_card

import androidx.lifecycle.SavedStateHandle
import com.knittrack.app.R
import com.knittrack.app.core.base.BaseTest
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.SyncStatus
import com.knittrack.app.domain.entity.CardNotes
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.CraftCard
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.RecordMetadata
import com.knittrack.app.domain.repository.CraftCardRepository
import com.knittrack.app.domain.service.GetProjectByIdService
import com.knittrack.app.presentation.feature_card.CraftCardContract.Effect
import com.knittrack.app.presentation.feature_card.CraftCardContract.Intent
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Карточка вещи: загрузка, правка и сохранение. */
@OptIn(ExperimentalCoroutinesApi::class)
class CraftCardViewModelTest : BaseTest() {

    private val projectId = ProjectId.create(7L)
    private val repository = mockk<CraftCardRepository>()
    private val getProjectById = mockk<GetProjectByIdService>()
    private val route = SavedStateHandle(mapOf("projectId" to projectId.value))

    private fun viewModel() = CraftCardViewModel(repository, getProjectById, route)

    private fun rename(name: String) = Intent.Edit { it.copy(notes = it.notes.copy(recipient = name)) }

    /** Проект с бисером и карточкой. */
    @Before
    fun openProject() {
        val project = Project(
            id = projectId, name = ProjectName.create("Браслет"), category = Category.BEADING,
            metadata = RecordMetadata(createdAt = 0L, updatedAt = 0L, syncStatus = SyncStatus.PENDING)
        )
        coEvery { getProjectById(projectId) } returns Result.Success(project)
        coEvery { repository.getCard(projectId) } returns Result.Success(CraftCard(CardNotes(recipient = "Мама")))
        coEvery { repository.saveCard(any(), any()) } returns Result.Success(Unit)
    }

    /** Карточка открывается с сохранёнными данными, правка сохраняется целиком. */
    @Test
    fun editedCardIsSaved() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(Category.BEADING, viewModel.state.value.category)
        assertEquals("Мама", viewModel.state.value.form.notes.recipient)
        assertFalse(viewModel.state.value.isChanged)

        viewModel.onIntent(rename("Илья"))
        assertTrue(viewModel.state.value.isChanged)
        viewModel.onIntent(Intent.Save)

        assertEquals(Effect.Saved, viewModel.effect.first())
        assertFalse(viewModel.state.value.isChanged)
        coVerify(exactly = 1) { repository.saveCard(projectId, CraftCard(CardNotes(recipient = "Илья"))) }
    }

    /** С непонятным числом карточка не сохраняется, а человек узнаёт почему. */
    @Test
    fun wrongNumberIsNotSaved() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onIntent(Intent.Edit { it.copy(swatchSide = "много") })
        viewModel.onIntent(Intent.Save)

        assertEquals(Effect.ShowError(R.string.error_card_numbers), viewModel.effect.first())
        coVerify(exactly = 0) { repository.saveCard(any(), any()) }
    }

    /** Если карточка не прочиталась, пустая форма не затрёт её. */
    @Test
    fun unreadCardIsNotOverwritten() = runTest {
        coEvery { repository.getCard(projectId) } returns Result.Error(AppError.DatabaseError(IllegalStateException()))
        val viewModel = viewModel()

        assertEquals(Effect.ShowError(R.string.error_card_load), viewModel.effect.first())
        viewModel.onIntent(rename("Илья"))
        viewModel.onIntent(Intent.Save)
        advanceUntilIdle()

        coVerify(exactly = 0) { repository.saveCard(any(), any()) }
    }

    /** Набранное возвращается после выгрузки приложения и всё ещё считается несохранённым. */
    @Test
    fun draftSurvivesProcessDeath() = runTest {
        viewModel().also { advanceUntilIdle() }.onIntent(rename("Илья"))

        val restored = viewModel()
        advanceUntilIdle()

        assertEquals("Илья", restored.state.value.form.notes.recipient)
        assertTrue(restored.state.value.isChanged)
    }
}
