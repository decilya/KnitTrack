package com.knittrack.app.data.repository

import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.model.CraftCardWithProject
import com.knittrack.app.data.dto.CraftCardDto
import android.database.SQLException
import com.google.gson.stream.MalformedJsonException
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.data.dto.ExportDataDto
import com.knittrack.app.data.dto.PatternDto
import com.knittrack.app.data.dto.PatternOperationDto
import com.knittrack.app.data.dto.PatternRepeatDto
import com.knittrack.app.data.dto.PatternRowDto
import com.knittrack.app.data.dto.ProjectDto
import com.knittrack.app.data.dto.SessionDto
import com.knittrack.app.data.dto.SettingsDto
import com.knittrack.app.data.dto.SymbolDto
import com.knittrack.app.data.local.exceptions.ImportRowConflictException
import com.knittrack.app.data.mapper.toDomain
import com.knittrack.app.data.mapper.withoutPatternLink
import com.knittrack.app.data.parser.BackupImportVisitor
import com.knittrack.app.data.parser.BackupJsonParser
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.model.PatternRepeatWithId
import com.knittrack.app.domain.model.PatternRowWithId
import com.knittrack.app.domain.repository.BackupRepository
import com.knittrack.app.domain.repository.DataImporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject

/** Техническое исключение для отката транзакции при ошибке импорта. */
private class ImportRollbackException(val error: AppError) : Exception()

/**
 * Реализация [DataImporter]: файл читает [BackupJsonParser], в базу пишет [BackupRepository].
 * Импорт — одна транзакция: при любой ошибке в базе не остаётся ничего.
 */
class DataImporterImpl @Inject constructor(
    private val backupRepository: BackupRepository,
    private val parser: BackupJsonParser,
    private val preferences: BackupPreferences,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : DataImporter {

    override suspend fun importFrom(inputStream: InputStream): Result<Unit> =
        withContext(dispatcher) {
            try {
                val visitor = RemappingImportVisitor(backupRepository)
                backupRepository.withTransaction {
                    parser.parse(inputStream, visitor)
                    visitor.requireBackup()
                    visitor.deleteRowsMissingInBackup()
                    backupRepository.recomputeProjectTotals()
                }
                visitor.settings?.let { preferences.apply(it) }
                Result.Success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "importFrom failed")
                Result.Error(e.toImportError())
            }
        }

    /**
     * Сбои устройства и базы отделены от испорченного файла. Всё остальное брошено при разборе
     * содержимого: Gson, проверки Value Objects, `null` вместо обязательного поля.
     */
    private fun Exception.toImportError(): AppError = when (this) {
        is ImportRollbackException -> error
        is ImportRowConflictException -> AppError.ValidationError(ErrorCode.IMPORT_ROW_CONFLICT)
        is SQLException -> AppError.DatabaseError(this)
        is IOException -> if (isBrokenJson()) invalidBackup() else AppError.IoError(this)
        else -> invalidBackup()
    }

    /** Обрыв файла и неверный синтаксис Gson тоже сообщает через [IOException]. */
    private fun IOException.isBrokenJson(): Boolean = this is MalformedJsonException || this is EOFException
}

private fun invalidBackup() = AppError.ValidationError(ErrorCode.INVALID_BACKUP_OPERATIONS)

/**
 * Visitor импорта, переписывающий ссылки на схемы, ряды и символы при занятых ключах.
 *
 * Бэкап с другого устройства может содержать `patterns.id` / `pattern_rows.id`,
 * уже занятые другими локальными данными. Репозиторий возвращает карту
 * переназначенных id и кодов; visitor применяет её ко всем зависимым сущностям
 * (ряды, символы, раппорты, операции, проекты, сессии). Порядок секций в бэкапе
 * гарантирует, что родитель сохраняется раньше потомков.
 */
private class RemappingImportVisitor(
    private val backupRepository: BackupRepository
) : BackupImportVisitor {

    private var currentVersion = ""

    /** Настройки из бэкапа; применяются после успешной транзакции. */
    var settings: SettingsDto? = null
        private set
    private val patternIdMap = mutableMapOf<Long, Long>()
    private val rowIdMap = mutableMapOf<Long, Long>()
    private val projectIdMap = mutableMapOf<Long, Long>()
    private val symbolCodeMap = mutableMapOf<String, String>()
    private val patternsMatchedByUuid = mutableSetOf<Long>()

    /** Последний номер ряда в бэкапе у каждой схемы, которую он заменяет. */
    private val lastRowNumbers = mutableMapOf<Long, Int>()

    private fun patternId(backupId: Long): Long = patternIdMap.getOrDefault(backupId, backupId)

    private fun rowId(backupId: Long): Long = rowIdMap.getOrDefault(backupId, backupId)

    private fun symbolCode(backupCode: String): String = symbolCodeMap.getOrDefault(backupCode, backupCode)

    override suspend fun onVersion(version: String) {
        currentVersion = version
        if (version !in ExportDataDto.VERSIONS_WITH_PATTERN_LINKS) {
            Timber.w(
                "Backup version '%s' is older than '%s'; pattern links will be dropped",
                version,
                ExportDataDto.CURRENT_VERSION
            )
        }
    }

    /** Версию пишет каждый экспорт: без неё это чужой JSON, а не пустой бэкап. */
    fun requireBackup() {
        if (currentVersion.isEmpty()) throw ImportRollbackException(invalidBackup())
    }

    /** Лишние ряды заменённых схем видны, только когда прочитан весь файл: ряды приходят частями. */
    suspend fun deleteRowsMissingInBackup() = lastRowNumbers.forEach { (patternId, lastRowNumber) ->
        backupRepository.deleteRowsAfter(PatternId.create(patternId), lastRowNumber)
    }

    override suspend fun onSettings(settings: SettingsDto) {
        this.settings = settings
    }

    override suspend fun onPatternsBatch(batch: List<PatternDto>) {
        val saved = backupRepository.savePatternsBatch(batch.map { it.toDomain() })
        patternIdMap += saved.remappedIds
        patternsMatchedByUuid += saved.matchedByUuid
        lastRowNumbers += saved.replacedIds.associateWith { 0 }
    }

    override suspend fun onPatternRowsBatch(batch: List<PatternRowDto>) {
        val rows = batch.map { PatternRowWithId(PatternId.createOrDefault(patternId(it.patternId)), it.toDomain()) }
        rowIdMap += backupRepository.savePatternRowsBatch(rows, patternsMatchedByUuid)
        for ((patternId, row) in rows) {
            lastRowNumbers.computeIfPresent(patternId.value) { _, last -> maxOf(last, row.rowNumber.value) }
        }
    }

    override suspend fun onSymbolsBatch(batch: List<SymbolDto>) {
        symbolCodeMap += backupRepository.saveSymbolsBatch(
            batch.map { dto -> dto.copy(ownerPatternId = dto.ownerPatternId?.let(::patternId)).toDomain() }
        )
    }

    override suspend fun onPatternRepeatsBatch(batch: List<PatternRepeatDto>) {
        backupRepository.savePatternRepeatsBatch(
            batch.map { PatternRepeatWithId(PatternId.createOrDefault(patternId(it.patternId)), it.toDomain()) }
        )
    }

    override suspend fun onPatternOperationsBatch(batch: List<PatternOperationDto>) {
        val operations = batch.map { dto ->
            dto.copy(
                patternRowId = rowId(dto.patternRowId),
                symbolCode = symbolCode(dto.symbolCode),
                backSymbolCode = dto.backSymbolCode?.let(::symbolCode)
            ).toDomain()
        }
        when (val result = backupRepository.savePatternOperationsBatch(operations)) {
            is Result.Success -> Unit
            is Result.Error -> throw ImportRollbackException(result.error)
        }
    }

    override suspend fun onProjectsBatch(batch: List<ProjectDto>) {
        projectIdMap += backupRepository.saveProjectsBatch(batch.map { dto -> sanitize(dto).toDomain() })
    }

    /** Старые версии бэкапа теряют привязку к схеме, новые — переписываются по карте id. */
    private fun sanitize(dto: ProjectDto): ProjectDto =
        if (currentVersion in ExportDataDto.VERSIONS_WITH_PATTERN_LINKS) {
            dto.copy(
                patternId = dto.patternId?.let(::patternId),
                currentPatternRowId = dto.currentPatternRowId?.let(::rowId)
            )
        } else {
            dto.withoutPatternLink()
        }

    override suspend fun onCraftCardsBatch(batch: List<CraftCardDto>) {
        backupRepository.saveCraftCardsBatch(
            batch.map { CraftCardWithProject(ProjectId.create(localProjectId(it.projectId)), it.toDomain()) }
        )
    }

    override suspend fun onSessionsBatch(batch: List<SessionDto>) {
        backupRepository.saveSessionsBatch(batch.map { it.copy(projectId = localProjectId(it.projectId)).toDomain() })
    }

    /** Без проекта в бэкапе запись попала бы к постороннему локальному проекту с тем же id. */
    private fun localProjectId(backupId: Long): Long =
        projectIdMap[backupId]
            ?: throw ImportRollbackException(invalidBackup())
}
