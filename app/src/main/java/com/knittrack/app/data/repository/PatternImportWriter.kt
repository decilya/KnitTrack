package com.knittrack.app.data.repository

import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.data.local.PatternDao
import com.knittrack.app.data.local.PatternRepeatDao
import com.knittrack.app.data.local.SymbolDao
import com.knittrack.app.data.local.entity.PatternEntity
import com.knittrack.app.data.local.entity.PatternRowEntity
import com.knittrack.app.data.local.exceptions.ImportRowConflictException
import com.knittrack.app.data.mapper.toEntity
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternUuid
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.model.PatternImport

/**
 * Записывает схемы из копии: узнаёт свои, остальным при занятых ключах даёт новые.
 * Работает внутри транзакции импорта.
 */
internal class PatternImportWriter(
    private val patternDao: PatternDao,
    private val patternRepeatDao: PatternRepeatDao,
    private val symbolDao: SymbolDao,
    private val uuids: UuidGenerator
) {

    /**
     * Сохраняет схемы. С uuid схема узнаётся только по нему; без uuid (копия до 1.4) —
     * по совпадению id, названия, техники и направления. Содержимое узнанной схемы
     * удаляется: его место займёт содержимое копии.
     */
    suspend fun savePatterns(patterns: List<Pattern>): PatternImport {
        val remapped = mutableMapOf<Long, Long>()
        val matchedByUuid = mutableSetOf<Long>()
        val replaced = mutableSetOf<Long>()
        for (pattern in patterns) {
            val local = findLocal(pattern)
            val localId = if (local == null) insertPattern(pattern) else replacePattern(pattern, local)
            if (local != null) replaced += localId
            if (local != null && pattern.uuid != null) matchedByUuid += localId
            if (localId != pattern.id.value) remapped[pattern.id.value] = localId
        }
        return PatternImport(remapped, matchedByUuid, replaced)
    }

    private suspend fun findLocal(pattern: Pattern): PatternEntity? {
        val uuid = pattern.uuid ?: return patternDao.getPatternById(pattern.id.value)?.takeIf { it.isSamePatternAs(pattern) }
        return patternDao.getPatternByUuid(uuid.value)
    }

    /** Без uuid один id ничего не значит: на другом устройстве под ним может быть другая схема. */
    private fun PatternEntity.isSamePatternAs(pattern: Pattern): Boolean =
        name == pattern.name.value &&
            technique == pattern.reading.technique.name &&
            direction == pattern.reading.direction.name

    private suspend fun insertPattern(pattern: Pattern): Long {
        val uuid = pattern.uuid ?: PatternUuid.create(uuids.next())
        val incoming = pattern.copy(uuid = uuid).toEntity()
        val idIsTaken = patternDao.getPatternById(incoming.id) != null
        return patternDao.insertPatternOrThrow(if (idIsTaken) incoming.copy(id = 0L) else incoming)
    }

    /** Ряды остаются до [saveRows]: на них ссылаются проекты. */
    private suspend fun replacePattern(pattern: Pattern, local: PatternEntity): Long {
        patternDao.deleteOperationsOfPattern(local.id)
        patternRepeatDao.deleteRepeatsOfPattern(local.id)
        symbolDao.deleteSymbolsOfPattern(local.id)
        val incoming = pattern.copy(uuid = PatternUuid.create(local.uuid)).toEntity()
        patternDao.updatePattern(incoming.copy(id = local.id))
        return local.id
    }

    /**
     * Сохраняет ряды. Ряд, чей id занят рядом другой схемы, получает новый id.
     *
     * @param matchByNumber Схемы, ряды которых узнаются по номеру.
     * @return Карта «id в копии → новый id» только для переназначенных рядов.
     * @throws ImportRowConflictException если номер ряда занят другим рядом той же схемы.
     */
    suspend fun saveRows(rows: List<PatternRowEntity>, matchByNumber: Set<Long>): Map<Long, Long> =
        rows.associate { it.id to saveRow(it, it.patternId in matchByNumber) }.filter { (backupId, localId) -> backupId != localId }

    private suspend fun saveRow(row: PatternRowEntity, matchByNumber: Boolean): Long {
        val occupantId = patternDao.getRowIdAtPosition(row.patternId, row.rowNumber)
        if (occupantId != null && occupantId != row.id) {
            if (!matchByNumber) throw ImportRowConflictException(row.patternId, row.rowNumber)
            return occupantId
        }
        return when (patternDao.getRowPatternId(row.id)) {
            null -> patternDao.insertRowOrThrow(row)
            row.patternId -> {
                patternDao.updateRow(row)
                row.id
            }
            else -> patternDao.insertRowOrThrow(row.copy(id = 0L))
        }
    }

    /**
     * Сохраняет символы. Код уникален на всю базу: занятый символом другой схемы заменяется новым.
     *
     * @return Карта «код в копии → новый код» только для заменённых.
     */
    suspend fun saveSymbols(symbols: List<Symbol>): Map<String, String> {
        val newCodes = symbols.filter { isCodeTakenByOther(it) }.associate { it.code to uuids.next() }
        symbolDao.upsertSymbols(symbols.map { it.copy(code = newCodes.getOrDefault(it.code, it.code)).toEntity() })
        return newCodes
    }

    private suspend fun isCodeTakenByOther(symbol: Symbol): Boolean {
        val local = symbolDao.getSymbolByCode(symbol.code) ?: return false
        return local.ownerPatternId != symbol.ownerPatternId?.value
    }
}
