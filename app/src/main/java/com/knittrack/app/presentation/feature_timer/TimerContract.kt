package com.knittrack.app.presentation.feature_timer

import com.knittrack.app.domain.entity.Duration
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.RepeatPosition
import com.knittrack.app.domain.entity.RowCount
import com.knittrack.app.domain.entity.RowRepeat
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

        /** Номер текущего ряда схемы; `null` — по схеме ещё не начали или она не привязана. */
        val currentPatternRowNumber: Int? = null,
        /** Привязанная схема; `null` — её нет или она ещё загружается. */
        val chart: Pattern? = null,
        /** Вибрировать ли на прибавлении счётчиков. */
        val hapticsEnabled: Boolean = true,
        /** Не гасить экран, пока открыт счётчик. */
        val keepScreenOn: Boolean = true,
        /** Время, которое похоже на забытый таймер: перед сохранением его предлагают поправить. */
        val doubtfulTime: Duration? = null,
        /** Через сколько рядов повторяется узор; `null` — повтор не считают. */
        val repeat: RowRepeat? = null
    ) {
        /** Есть что сохранять: набрано время или ряды. */
        val hasSession: Boolean get() = elapsedTime > 0L || rowCount > 0

        /** Ряды проекта вместе с текущей сессией. */
        val knittedRows: Int get() = savedRowCount + rowCount

        /** Место в повторе узора. */
        val repeatPosition: RepeatPosition? get() = repeat?.at(RowCount.createOrDefault(knittedRows))

        /** Открытый проект. */
        val project: Project? get() = projects.find { it.id.value == projectId }

        /** Текущий ряд схемы. */
        val currentRow: PatternRow?
            get() = chart?.content?.rows?.find { it.rowNumber.value == currentPatternRowNumber }
    }

    /** Действия пользователя. */
    sealed class Intent {
        /** Запустить таймер. */
        object Start : Intent()
        /** Поставить на паузу. */
        object Pause : Intent()
        /** Сбросить время и ряды сессии, схема возвращается на столько же рядов. */
        object Reset : Intent()
        /** Сохранить сессию. */
        object SaveSession : Intent()
        /** Сохранить сессию с временем, которое подтвердил или поправил человек. */
        data class ConfirmTime(val duration: Duration) : Intent()
        /** Не сохранять пока: вернуться к счётчику. */
        object PostponeSaving : Intent()
        /** Прибавить ряд проекта и ряд схемы. */
        object IncrementRow : Intent()
        /** Убрать ряд, набранный в этой сессии, и вернуть схему. */
        object DecrementRow : Intent()

        /** Поставить число рядов проекта и повтор узора; схема сдвигается на ту же разницу. */
        data class SetRows(val total: RowCount, val repeat: RowRepeat?) : Intent()

        /** Перечитать схему: её могли изменить в редакторе. */
        object RefreshChart : Intent()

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
        /** Сессия сохранена. */
        object SessionSaved : Effect()
        /** Показать окно оценки приложения. */
        object RequestReview : Effect()
        /** Перейти к списку проектов. */
        object NavigateToProjects : Effect()
    }
}
