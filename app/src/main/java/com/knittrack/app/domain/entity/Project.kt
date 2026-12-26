package com.knittrack.app.domain.entity

import androidx.annotation.Keep

/**
 * Проект вязания: то, что вяжут. Прогресс, итоги и служебные метки — отдельные
 * объекты-значения со своими правилами.
 *
 * @property id Уникальный идентификатор проекта.
 * @property name Название проекта.
 * @property category Категория проекта.
 * @property metadata Метки создания, изменения и синхронизации.
 * @property progress Позиция вязания.
 * @property totals Накопленные итоги и цель.
 * @property uuid Устойчивый ключ; null — проект ещё не сохранён или пришёл из бэкапа до 1.4.
 */
@Keep
data class Project(
    val id: ProjectId = ProjectId.ZERO,
    val name: ProjectName,
    val category: Category,
    val metadata: RecordMetadata,
    val progress: KnittingProgress = KnittingProgress(),
    val totals: ProjectTotals = ProjectTotals(),
    val uuid: ProjectUuid? = null
)

/**
 * Можно ли открыть редактор схемы для проекта: только если схема привязана.
 * Единственная точка проверки для таймера и списка проектов.
 */
fun Project.canOpenPatternEditor(): Boolean = progress.patternId != null
