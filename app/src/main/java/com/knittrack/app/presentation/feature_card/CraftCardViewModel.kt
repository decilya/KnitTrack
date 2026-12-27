package com.knittrack.app.presentation.feature_card

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knittrack.app.R
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.CraftCard
import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.repository.CraftCardRepository
import com.knittrack.app.domain.service.GetProjectByIdService
import com.knittrack.app.presentation.navigation.PROJECT_ID_ARG
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

/** MVI-контракт карточки вещи. */
object CraftCardContract {
    /**
     * Состояние карточки.
     *
     * @property saved Форма, как она сохранена; null — ещё читается или не прочиталась.
     */
    data class State(
        val category: Category = Category.KNITTING,
        val form: CardForm = CardForm(),
        val saved: CardForm? = null,
        val isSaving: Boolean = false
    ) {
        /** Карточка для расчёта: по тому, что уже набрано и подходит этому виду работы. */
        val card: CraftCard = form.toCard().applicableTo(category)

        /** Есть что потерять при выходе. */
        val isChanged: Boolean get() = saved != null && form != saved
    }

    /** Действия пользователя. */
    sealed interface Intent {
        /** Поле изменено. */
        data class Edit(val change: (CardForm) -> CardForm) : Intent

        /** Нажато «Сохранить». */
        data object Save : Intent
    }

    /** Одноразовые события экрана. */
    sealed interface Effect {
        /** Карточка сохранена. */
        data object Saved : Effect

        /** Показать сообщение об ошибке. */
        data class ShowError(@StringRes val messageResId: Int) : Effect
    }
}

/** ViewModel карточки вещи. Набранное, но не сохранённое переживает выгрузку приложения. */
@HiltViewModel
class CraftCardViewModel @Inject constructor(
    private val repository: CraftCardRepository,
    private val getProjectById: GetProjectByIdService,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val projectId = ProjectId.create(checkNotNull(savedStateHandle.get<Long>(PROJECT_ID_ARG)))

    private val _state = MutableStateFlow(CraftCardContract.State())
    val state: StateFlow<CraftCardContract.State> = _state.asStateFlow()

    private val _effect = Channel<CraftCardContract.Effect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val loaded = getProjectById(projectId).flatMap { project ->
            repository.getCard(projectId).map { card -> project.category to CardForm.of(card) }
        }
        when (loaded) {
            is Result.Success -> {
                val (category, saved) = loaded.data
                _state.update { it.copy(category = category, form = savedStateHandle[DRAFT] ?: saved, saved = saved) }
            }
            is Result.Error -> {
                Timber.e(loaded.error.cause, "Failed to load craft card")
                _effect.send(CraftCardContract.Effect.ShowError(R.string.error_card_load))
            }
        }
    }

    /** Обрабатывает действие пользователя. До загрузки ничего не меняет: правка затёрла бы карточку. */
    fun onIntent(intent: CraftCardContract.Intent) {
        if (_state.value.saved == null) return
        when (intent) {
            is CraftCardContract.Intent.Edit -> {
                _state.update { it.copy(form = intent.change(it.form)) }
                savedStateHandle[DRAFT] = _state.value.form
            }
            CraftCardContract.Intent.Save -> save()
        }
    }

    private fun save() {
        val current = _state.value
        if (current.isSaving) return
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val effect = if (current.form.isValid) store(current) else invalidNumbers()
            _state.update { it.copy(isSaving = false) }
            _effect.send(effect)
        }
    }

    private suspend fun store(current: CraftCardContract.State): CraftCardContract.Effect =
        when (val result = repository.saveCard(projectId, current.form.toCard())) {
            is Result.Success -> {
                _state.update { it.copy(saved = current.form) }
                CraftCardContract.Effect.Saved
            }
            is Result.Error -> {
                Timber.e(result.error.cause, "Failed to save craft card")
                CraftCardContract.Effect.ShowError(R.string.error_card_save)
            }
        }

    private fun invalidNumbers() = CraftCardContract.Effect.ShowError(R.string.error_card_numbers)

    private companion object {
        const val DRAFT = "draft"
    }
}
