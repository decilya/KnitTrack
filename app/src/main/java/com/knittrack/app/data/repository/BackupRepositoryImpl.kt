package com.knittrack.app.data.repository

import com.knittrack.app.domain.entity.ProjectId
import com.knittrack.app.domain.model.CraftCardWithProject
import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.TimeProvider
import com.knittrack.app.core.common.UuidGenerator
import com.knittrack.app.data.local.AppDatabase
import com.knittrack.app.domain.model.PatternImport
import com.knittrack.app.data.local.ProjectDao
import com.knittrack.app.data.local.SessionDao
import com.knittrack.app.data.local.entity.ProjectEntity
import com.knittrack.app.data.local.entity.SessionEntity
import com.knittrack.app.data.mapper.toDomain
import com.knittrack.app.data.mapper.toEntity
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternOperation
import com.knittrack.app.domain.entity.Project
import com.knittrack.app.domain.entity.ProjectUuid
import com.knittrack.app.domain.entity.Session
import com.knittrack.app.domain.entity.SessionUuid
import com.knittrack.app.domain.entity.Symbol
import com.knittrack.app.domain.repository.BackupRepository
import javax.inject.Inject
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.model.PatternRepeatWithId
import com.knittrack.app.domain.model.PatternRowWithId

/**
 * Реализация [BackupRepository] на базе Room.
 */
class BackupRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val projectDao: ProjectDao,
    private val sessionDao: SessionDao,
    private val uuids: UuidGenerator,
    private val timeProvider: TimeProvider
) : BackupRepository {

    private val patternWriter =
        PatternImportWriter(database.patternDao(), database.patternRepeatDao(), database.symbolDao(), uuids)

    override suspend fun <T> withTransaction(block: suspend () -> T): T {
        return database.withTransaction { block() }
    }

    override suspend fun savePatternsBatch(patterns: List<Pattern>): PatternImport =
        patternWriter.savePatterns(patterns)

    override suspend fun savePatternRowsBatch(
        rows: List<PatternRowWithId>,
        matchByNumber: Set<Long>
    ): Map<Long, Long> =
        patternWriter.saveRows(rows.map { it.row.toEntity(it.patternId.value) }, matchByNumber)

    override suspend fun deleteRowsAfter(patternId: PatternId, lastRowNumber: Int) {
        val patternDao = database.patternDao()
        for (row in patternDao.getRowsForPattern(patternId.value).filter { it.rowNumber > lastRowNumber }) {
            // Сначала прогресс проектов на этом ряду: иначе триггер не даст удалить ряд.
            projectDao.clearProgressForRow(row.id, timeProvider.currentTimeMillis())
            patternDao.deleteRow(row.id)
        }
    }

    override suspend fun saveSymbolsBatch(symbols: List<Symbol>): Map<String, String> =
        patternWriter.saveSymbols(symbols)

    override suspend fun savePatternRepeatsBatch(repeats: List<PatternRepeatWithId>) {
        database.patternRepeatDao().upsertRepeats(
            repeats.map { it.repeat.toEntity(it.patternId.value) }
        )
    }

    override suspend fun savePatternOperationsBatch(operations: List<PatternOperation>): Result<Unit> {
        return try {
            database.patternDao().upsertOperations(operations.map { it.toEntity() })
            Result.Success(Unit)
        } catch (e: SQLiteConstraintException) {
            // Нарушение FK (row/symbol) или триггера repeat_code.
            // Для Application-слоя это единая семантика: бэкап содержит
            // невалидные операции.
            Result.Error(AppError.ValidationError(ErrorCode.INVALID_BACKUP_OPERATIONS))
        }
    }

    override suspend fun saveProjectsBatch(batch: List<Project>): Map<Long, Long> =
        batch.associate { it.id.value to saveProject(it) }

    private suspend fun saveProject(project: Project): Long {
        val local = findLocal(project)
        val uuid = local?.uuid ?: project.uuid?.value ?: uuids.next()
        val imported = project.copy(uuid = ProjectUuid.create(uuid)).toEntity()
        if (local != null) {
            projectDao.updateProject(imported.copy(id = local.id))
            return local.id
        }
        return projectDao.insertProject(if (projectDao.exists(imported.id)) imported.copy(id = 0L) else imported)
    }

    private suspend fun findLocal(project: Project): ProjectEntity? {
        val uuid = project.uuid ?: return projectDao.findByCreation(project.metadata.createdAt, project.name.value)
        return projectDao.findByUuid(uuid.value)
    }

    override suspend fun saveCraftCardsBatch(batch: List<CraftCardWithProject>) =
        batch.forEach { database.craftCardDao().replaceCard(it.card.toEntity(it.projectId.value)) }

    override suspend fun saveSessionsBatch(batch: List<Session>) = batch.forEach { saveSession(it) }

    private suspend fun saveSession(session: Session) {
        val local = findLocal(session)
        val uuid = local?.uuid ?: session.uuid?.value ?: uuids.next()
        val imported = session.copy(uuid = SessionUuid.create(uuid)).toEntity()
        when {
            local != null -> sessionDao.updateSession(imported.copy(id = local.id))
            sessionDao.getSessionById(imported.id) != null -> sessionDao.insertSession(imported.copy(id = 0L))
            else -> sessionDao.insertSession(imported)
        }
    }

    private suspend fun findLocal(session: Session): SessionEntity? {
        val uuid = session.uuid ?: return sessionDao.findByStart(session.projectId.value, session.startTimestamp)
        return sessionDao.findByUuid(uuid.value)
    }

    override suspend fun recomputeProjectTotals() {
        projectDao.recomputeTotalsFromSessions()
    }

    override suspend fun <T> exportSnapshot(block: suspend (BackupRepository.ExportContext) -> T): T {
        return database.withTransaction { block(SnapshotContext()) }
    }

    private inner class SnapshotContext : BackupRepository.ExportContext {
        override suspend fun forEachPattern(action: suspend (Pattern) -> Unit) {
            for (entity in database.patternDao().getAllPatterns()) {
                action(entity.toDomain(emptyList()))
            }
        }

        override suspend fun forEachPatternRow(action: suspend (PatternRowWithId) -> Unit) {
            for (entity in database.patternDao().getAllRows()) {
                val patternId = PatternId.createOrDefault(entity.patternId)
                action(PatternRowWithId(patternId, entity.toDomain()))
            }
        }

        override suspend fun forEachSymbol(action: suspend (Symbol) -> Unit) {
            for (entity in database.symbolDao().getAllSymbols()) {
                action(entity.toDomain())
            }
        }

        override suspend fun forEachPatternRepeat(action: suspend (PatternRepeatWithId) -> Unit) {
            for (entity in database.patternRepeatDao().getAllRepeats()) {
                val patternId = PatternId.createOrDefault(entity.patternId)
                action(PatternRepeatWithId(patternId, entity.toDomain()))
            }
        }

        override suspend fun forEachPatternOperation(action: suspend (PatternOperation) -> Unit) {
            val symbols = database.symbolDao().getAllSymbols().associateBy { it.code }
            for (entity in database.patternDao().getAllOperations()) {
                val symbol = symbols[entity.symbolCode]?.toDomain()
                    ?: missingSymbol(entity.symbolCode)
                val back = entity.backSymbolCode?.let { code ->
                    symbols[code]?.toDomain() ?: missingSymbol(code)
                }
                action(entity.toDomain(symbol, back))
            }
        }

        override suspend fun forEachProject(action: suspend (Project) -> Unit) {
            for (entity in projectDao.getAllProjects()) {
                action(entity.toDomain())
            }
        }

        override suspend fun forEachCraftCard(action: suspend (CraftCardWithProject) -> Unit) {
            for (entity in database.craftCardDao().getAllCards()) {
                action(CraftCardWithProject(ProjectId.create(entity.card.projectId), entity.toDomain()))
            }
        }

        override suspend fun forEachSession(action: suspend (Session) -> Unit) {
            for (entity in sessionDao.getAllSessions()) {
                action(entity.toDomain())
            }
        }

        private fun missingSymbol(code: String): Nothing =
            throw IllegalStateException("Символ $code не найден при экспорте операции")
    }
}
