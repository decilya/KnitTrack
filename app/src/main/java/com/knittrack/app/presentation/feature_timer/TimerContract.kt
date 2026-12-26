package com.knittrack.app.presentation.feature_timer

import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.service.TimerState

/**
 * MVI-контракт экрана таймера.
 *
 * State — единый снапшот для UI. Intent — действия пользователя.
 * Effect — одноразовые события (snackbar, навигация, запрос permission).
 */
object TimerContract {

    /** Состояние экрана таймера. */
    data class State(
        val elapsedTime: Long = 0L,
        val status: TimerState = TimerState.IDLE,
        val projectId: Long? = null,
        val startTimestamp: Long = 0L,
        val rowCount: Int = 0,
        /** Ряды, уже сохранённые в проекте прошлыми сессиями. */
        val savedRowCount: Int = 0,
        val currentStitch: Int = 0,
        val targetRowCount: Int? = null,
        val projects: List<Project> = emptyList(),
        /**
         * Флаг активного сохранения сессии.
         *
         * Защищает от двойного тапа по кнопке Save: пока true — повторный
         * [Intent.SaveSession] игнорируется, кнопка в UI disabled.
         */
        val isSaving: Boolean = false,

        /**
         * Номер текущего ряда по схеме (1-based), `null` — прогресс по схеме
         * ещё не начат (`currentPatternRowId` у проекта = null). Источник:
         * [com.knittrack.app.domain.entity.Project.currentRowNumber],
         * обновляется после успешного [Intent.MarkNextPatternRow].
         *
         * ВАЖНО: не путать с [rowCount] — это локальный счётчик сессии
         * (в незавершённой сессии, идёт в `SaveSessionParams.rowCount`).
         * По аналогии с KnitCompanion: One-Tap Marker (это поле) и
         * Simple Counter ([rowCount]) — независимые счётчики.
         */
        val currentPatternRowNumber: Int? = null,

        /**
         * Флаг активной отметки следующего ряда схемы.
         *
         * Защищает от двойного тапа: пока `true` — повторный
         * [Intent.MarkNextPatternRow] игнорируется, кнопка в UI disabled.
         */
        val isMarkingRow: Boolean = false,
        /** Вибрировать ли на прибавлении счётчиков. */
        val hapticsEnabled: Boolean = true
    ) {
        /** Есть что сохранять: набрано время или ряды. */
        val hasSession: Boolean get() = elapsedTime > 0L || rowCount > 0
    }

    /** Действия пользователя. */
    sealed class Intent {
        /** Запустить таймер. */
        object Start : Intent()
        /** Поставить на паузу. */
        object Pause : Intent()
        /** Сбросить таймер. */
        object Reset : Intent()
        /** Сохранить сессию. */
        object SaveSession : Intent()
        /** Увеличить счётчик рядов. */
        object IncrementRow : Intent()
        /** Уменьшить счётчик рядов. */
        object DecrementRow : Intent()

        /**
         * Отметить следующий ряд схемы как связанный.
         *
         * В отличие от [IncrementRow] (локальный счётчик сессии),
         * обновляет `Project.currentPatternRowId` в БД через
         * [com.knittrack.app.domain.service.MarkNextRowUseCase].
         */
        object MarkNextPatternRow : Intent()

        /** Увеличить счётчик петель. */
        object IncrementStitch : Intent()
        /** Уменьшить счётчик петель. */
        object DecrementStitch : Intent()
    }

    /** Одноразовые события экрана. */
    sealed class Effect {
        /** Показать сообщение об ошибке. */
        data class ShowError(@androidx.annotation.StringRes val messageResId: Int) : Effect() {
            init {
                require(messageResId != 0) { "messageResId должен быть строковым ресурсом" }
            }
        }
        /** Таймер пошёл: нужен foreground-сервис с уведомлением. */
        object TimerStarted : Effect()
        /** Сессия сохранена. */
        object SessionSaved : Effect()
        /** Перейти к списку проектов. */
        object NavigateToProjects : Effect()
    }
}
