package com.knittrack.app.data.local

import androidx.room.withTransaction
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.localization.LocaleService
import com.knittrack.app.data.repository.databaseCall
import kotlinx.coroutines.flow.filterNotNull
import javax.inject.Inject

/**
 * Держит названия готовых схем на языке приложения: в базу они попали на языке первого запуска.
 * Название, которое изменил пользователь, остаётся.
 */
class StarterPatternTranslator @Inject constructor(
    private val database: AppDatabase,
    private val patternDao: PatternDao,
    private val localeService: LocaleService
) {
    /** Переводит названия сейчас и при каждой смене языка, пока не отменят корутину. */
    suspend fun follow() = localeService.language.filterNotNull().collect { language ->
        databaseCall("translateStarterPatterns") {
            database.withTransaction { translateTo(language) }
            Result.Success(Unit)
        }
    }

    private suspend fun translateTo(language: String) {
        val translated = localeService.contextIn(language)
        val known = localeService.supportedLanguages.map { localeService.contextIn(it.code) }
        STARTER_PATTERNS.forEach { pattern ->
            patternDao.replaceName(
                uuid = pattern.uuid,
                oldNames = known.map { it.getString(pattern.nameRes) },
                newName = translated.getString(pattern.nameRes)
            )
        }
    }
}
