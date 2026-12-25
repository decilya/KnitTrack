package com.knittrack.app.presentation.feature_pattern_editor

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.knittrack.app.R
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.flow.Flow
import timber.log.Timber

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
                is PatternEditorContract.Effect.OperationAdded -> Unit
            }
        }
    }
}

/**
 * Лаунчер системного диалога «Сохранить как», передающий открытый поток в [onStream].
 *
 * @param mimeType MIME-тип создаваемого документа.
 * @param onStream Получатель потока; поток закрывает получатель.
 */
@Composable
internal fun rememberExportLauncher(
    mimeType: String,
    onStream: (OutputStream) -> Unit
): ActivityResultLauncher<String> {
    val context = LocalContext.current
    return rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mimeType)) { uri ->
        if (uri != null) context.openExportStream(uri, onStream)
    }
}

private fun Context.openExportStream(uri: Uri, onStream: (OutputStream) -> Unit) {
    val stream = try {
        contentResolver.openOutputStream(uri)
    } catch (e: IOException) {
        Timber.e(e, "Не удалось открыть файл экспорта")
        null
    } catch (e: SecurityException) {
        Timber.e(e, "Нет доступа к файлу экспорта")
        null
    }
    if (stream != null) onStream(stream) else showToast(R.string.export_open_failed)
}

private fun Context.showToast(@StringRes messageResId: Int) {
    Toast.makeText(this, getString(messageResId), Toast.LENGTH_SHORT).show()
}
