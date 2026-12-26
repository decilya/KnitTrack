package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.core.common.AppError
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.service.ExportPatternPdfParams
import com.knittrack.app.domain.service.ExportPatternSvgParams
import com.knittrack.app.presentation.feature_pattern_editor.PatternEditorContract.Effect
import com.knittrack.app.presentation.feature_pattern_editor.PatternEditorContract.Intent
import io.mockk.coEvery
import io.mockk.coVerify
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Экспорт открытой схемы в SVG и PDF. */
@OptIn(ExperimentalCoroutinesApi::class)
class PatternEditorExportTest : PatternEditorViewModelTestBase() {

    private val stream = ByteArrayOutputStream()

    /** Каждый формат пишется своим сценарием, экран узнаёт об успехе. */
    @Test
    fun bothFormatsReportSuccess() = runTest {
        coEvery { getPatternByIdService(PatternId.create(1L)) } returns Result.Success(pattern())
        coEvery { exportPatternSvgUseCase(any()) } returns Result.Success(Unit)
        coEvery { exportPatternPdfUseCase(any()) } returns Result.Success(Unit)
        val viewModel = createViewModel()
        advanceUntilIdle()

        listOf(Intent.ExportSvg(stream), Intent.ExportPdf(stream)).forEach { intent ->
            viewModel.onIntent(intent)
            assertEquals(Effect.ExportSuccess, viewModel.effect.first())
        }

        coVerify(exactly = 1) { exportPatternSvgUseCase(ExportPatternSvgParams(pattern(), stream)) }
        coVerify(exactly = 1) { exportPatternPdfUseCase(ExportPatternPdfParams(pattern(), stream)) }
    }

    /** Ошибка записи доходит до экрана. */
    @Test
    fun failureIsReported() = runTest {
        coEvery { exportPatternSvgUseCase(any()) } returns
            Result.Error(AppError.ValidationError(ErrorCode.SCHEMA_EMPTY))
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onIntent(Intent.ExportSvg(stream))

        assertEquals(Effect.ExportError, viewModel.effect.first())
    }
}
