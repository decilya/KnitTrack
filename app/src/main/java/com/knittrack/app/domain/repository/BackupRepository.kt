package com.knittrack.app.domain.repository

import com.knittrack.app.domain.model.CraftCardWithProject
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.model.PatternRepeatWithId
import com.knittrack.app.domain.model.PatternImport
import com.knittrack.app.domain.model.PatternRowWithId

/**
 * Контракт для работы с бэкапом на уровне БД.
 * 
 * Позволяет изолировать DataExporter и DataImporter от прямого использования Room.
 */
interface BackupRepository {
    /** Выполняет [block] в одной транзакции БД. */
    suspend fun <T> withTransaction(block: suspend () -> T): T
    /**
     * Сохраняет батч схем. Если локальная схема с тем же id — другая
     * (бэкап с другого устройства), схема из бэкапа получает новый id.
     * У узнанной схемы петли, раппорты и свои символы удаляются: их заменит содержимое бэкапа.
     *
     * @return Какие схемы узнаны и какие получили новый id.
     */
    suspend fun savePatternsBatch(patterns: List<Pattern>): PatternImport
    /**
     * Сохраняет батч рядов схем вместе с их patternId. Ряд, чей id занят
     * рядом другой схемы, получает новый id.
     *
     * @param rows Ряды с id схемы.
     * @param matchByNumber Схемы, ряды которых узнаются по номеру, а не по id.
     * @return Карта «id в бэкапе → новый id» только для переназначенных рядов.
     */
    suspend fun savePatternRowsBatch(rows: List<PatternRowWithId>, matchByNumber: Set<Long>): Map<Long, Long>
    /** Удаляет ряды схемы с номером больше [lastRowNumber]: в бэкапе их нет. Место проектов на них сбрасывается. */
    suspend fun deleteRowsAfter(patternId: PatternId, lastRowNumber: Int)
    /**
     * Сохраняет пачку символов. Код, занятый символом другой схемы, заменяется новым.
     *
     * @return Карта «код в бэкапе → новый код» только для заменённых.
     */
    suspend fun saveSymbolsBatch(symbols: List<Symbol>): Map<String, String>
    /**
     * Сохраняет батч раппортов схем вместе с их patternId.
     *
     * @param repeats Раппорты с id схемы.
     */
    suspend fun savePatternRepeatsBatch(repeats: List<PatternRepeatWithId>)
    /**
     * Сохраняет батч операций.
     * @return [Result.Success] или [Result.Error] при нарушении FK/триггеров.
     */
    suspend fun savePatternOperationsBatch(operations: List<PatternOperation>): Result<Unit>
    /**
     * Сохраняет пачку проектов. Известный проект обновляется, неизвестный с занятым id получает новый.
     *
     * @return Карта «id в бэкапе → локальный id» для каждого проекта.
     */
    suspend fun saveProjectsBatch(batch: List<Project>): Map<Long, Long>
    /** Сохраняет пачку карточек вместо прежних; `projectId` уже должен быть локальным. */
    suspend fun saveCraftCardsBatch(batch: List<CraftCardWithProject>)
    /** Сохраняет пачку сессий по тем же правилам; `projectId` уже должен быть локальным. */
    suspend fun saveSessionsBatch(batch: List<Session>)

    /**
     * Пересчитывает агрегированные totals проектов
     * (total_time_seconds, total_rows) из SUM(sessions) для всех проектов.
     *
     * Инвариант: projects.total_* == SUM(sessions.duration_seconds/row_count).
     * Импорт перезаписывает totals значениями из бэкапа, которые могут
     * расходиться с актуальной суммой сессий (бэкап старше последних
     * локальных сессий или totals устарели на момент экспорта). После
     * импорта DataImporterImpl вызывает этот метод для восстановления
     * инварианта.
     */
    suspend fun recomputeProjectTotals()

    /** Даёт [block] согласованный снимок данных для экспорта. */
    suspend fun <T> exportSnapshot(block: suspend (ExportContext) -> T): T

    /** Построчное чтение данных внутри снимка. */
    interface ExportContext {
        /** Обходит все схемы. */
        suspend fun forEachPattern(action: suspend (Pattern) -> Unit)
        /**
         * Итерирует по всем рядам всех схем (с patternId).
         *
         * @param action Колбэк, вызываемый для каждого ряда.
         */
        suspend fun forEachPatternRow(action: suspend (PatternRowWithId) -> Unit)
        /** Обходит все символы. */
        suspend fun forEachSymbol(action: suspend (Symbol) -> Unit)
        /**
         * Итерирует по всем раппортам всех схем (с patternId).
         *
         * @param action Колбэк, вызываемый для каждого раппорта.
         */
        suspend fun forEachPatternRepeat(action: suspend (PatternRepeatWithId) -> Unit)
        /** Обходит все операции. */
        suspend fun forEachPatternOperation(action: suspend (PatternOperation) -> Unit)
        /** Обходит все проекты. */
        suspend fun forEachProject(action: suspend (Project) -> Unit)
        /** Обходит все карточки вещей. */
        suspend fun forEachCraftCard(action: suspend (CraftCardWithProject) -> Unit)
        /** Обходит все сессии. */
        suspend fun forEachSession(action: suspend (Session) -> Unit)
    }
}
