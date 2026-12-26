package com.knittrack.app.domain.service

import com.knittrack.app.core.base.BaseUseCase
import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.Result
import com.knittrack.app.core.di.IoDispatcher
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.repository.PatternImageExporter
import kotlinx.coroutines.CoroutineDispatcher
import java.io.IOException
import java.io.OutputStream
import javax.inject.Inject

/**
 * Параметры экспорта схемы в SVG.
 *
 * @property pattern Схема для отрисовки.
 * @property outputStream Поток для записи SVG. Не закрывается здесь.
 */
data class ExportPatternSvgParams(
    val pattern: Pattern,
    val outputStream: OutputStream
)

/** Экспорт схемы в SVG. Поток не закрывает: им владеет вызывающий. */
class ExportPatternSvgUseCase @Inject constructor(
    private val imageExporter: PatternImageExporter,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher
) : BaseUseCase<ExportPatternSvgParams, Unit>(dispatcher) {

    override suspend fun execute(params: ExportPatternSvgParams): Result<Unit> =
        imageExporter.exportToSvg(params.pattern).flatMap { svg -> params.outputStream.writeText(svg) }

    private fun OutputStream.writeText(text: String): Result<Unit> = try {
        write(text.toByteArray())
        flush()
        Result.Success(Unit)
    } catch (e: IOException) {
        Result.Error(AppError.IoError(e))
    }
}
