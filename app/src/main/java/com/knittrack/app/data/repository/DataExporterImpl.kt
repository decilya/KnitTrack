package com.knittrack.app.data.repository

import com.knittrack.app.data.dto.CraftCardDto
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.common.TimeProvider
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
import com.knittrack.app.data.mapper.toDto
import com.knittrack.app.data.parser.BackupExportSource
import com.knittrack.app.data.parser.BackupJsonParser
import com.knittrack.app.domain.repository.BackupRepository
import com.knittrack.app.domain.repository.DataExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.IOException
import java.io.OutputStream
import javax.inject.Inject

/** Пишет копию данных одним снимком базы: таблицы согласованы между собой. */
class DataExporterImpl @Inject constructor(
    private val backupRepository: BackupRepository,
    private val parser: BackupJsonParser,
    private val timeProvider: TimeProvider,
    private val preferences: BackupPreferences,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : DataExporter {

    override suspend fun exportTo(outputStream: OutputStream): Result<Unit> = withContext(dispatcher) {
        try {
            val settings = preferences.read()
            backupRepository.exportSnapshot { context ->
                parser.write(outputStream, SnapshotSource(context, settings, timeProvider.currentTimeMillis()))
            }
            Result.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Timber.e(e, "exportTo failed: I/O error")
            Result.Error(AppError.IoError(e))
        } catch (e: Exception) {
            Timber.e(e, "exportTo failed")
            Result.Error(AppError.DatabaseError(e))
        }
    }

    /** Отдаёт записи снимка в виде DTO, по одной, чтобы не держать всю базу в памяти. */
    private class SnapshotSource(
        private val context: BackupRepository.ExportContext,
        override val settings: SettingsDto,
        override val exportDate: Long
    ) : BackupExportSource {
        override val version: String = ExportDataDto.CURRENT_VERSION

    override suspend fun forEachPattern(action: suspend (PatternDto) -> Unit) {
        context.forEachPattern { action(it.toDto()) }
    }

    override suspend fun forEachPatternRow(action: suspend (PatternRowDto) -> Unit) {
        context.forEachPatternRow { action(it.row.toDto(it.patternId.value)) }
    }

    override suspend fun forEachSymbol(action: suspend (SymbolDto) -> Unit) {
        context.forEachSymbol { action(it.toDto()) }
    }

    override suspend fun forEachPatternRepeat(action: suspend (PatternRepeatDto) -> Unit) {
        context.forEachPatternRepeat { action(it.repeat.toDto(it.patternId.value)) }
    }

    override suspend fun forEachPatternOperation(action: suspend (PatternOperationDto) -> Unit) {
        context.forEachPatternOperation { action(it.toDto()) }
    }

    override suspend fun forEachProject(action: suspend (ProjectDto) -> Unit) {
        context.forEachProject { action(it.toDto()) }
    }

    override suspend fun forEachCraftCard(action: suspend (CraftCardDto) -> Unit) {
        context.forEachCraftCard { action(it.card.toDto(it.projectId.value)) }
    }

    override suspend fun forEachSession(action: suspend (SessionDto) -> Unit) {
        context.forEachSession { action(it.toDto()) }
    }
    }
}
