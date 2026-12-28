package com.knittrack.app.presentation.feature_pattern_editor

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.knittrack.app.R
import com.knittrack.app.presentation.common.openForWriting
import java.io.OutputStream
import kotlinx.coroutines.flow.Flow

/**
 * Показывает одноразовые события редактора: ошибки операций и результат экспорта.
 *
 * @param effects Поток эффектов из [PatternEditorViewModel].
 */
@Composable
internal fun PatternEditorEffects(effects: Flow<PatternEditorContract.Effect>) {
    val context = LocalContext.current
    LaunchedEffect(effects) {
        effects.collect { effect ->
            when (effect) {
                is PatternEditorContract.Effect.ShowError -> context.showToast(effect.messageResId)
                is PatternEditorContract.Effect.ExportSuccess -> context.showToast(R.string.export_success)
                is PatternEditorContract.Effect.ExportError -> context.showToast(R.string.export_failed)
            }
        }
    }
}

/**
 * Лаунчер системного диалога «Сохранить как».
 *
 * @param mimeType MIME-тип создаваемого документа.
 * @param onChosen Получает способ открыть выбранный файл.
 */
@Composable
internal fun rememberExportLauncher(
    mimeType: String,
    onChosen: (open: () -> OutputStream?) -> Unit
): ActivityResultLauncher<String> {
    val files = LocalContext.current.contentResolver
    return rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mimeType)) { uri ->
        if (uri != null) onChosen { files.openForWriting(uri) }
    }
}

private fun Context.showToast(@StringRes messageResId: Int) {
    Toast.makeText(this, getString(messageResId), Toast.LENGTH_SHORT).show()
}
