package com.knittrack.app.presentation.feature_settings

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.knittrack.app.R
import java.io.Closeable
import java.io.IOException
import timber.log.Timber

private const val BACKUP_FILE = "knittrack_backup.json"
private const val BACKUP_TYPE = "application/json"

/** Копия данных: сохранить в файл и загрузить из файла. */
@Composable
internal fun BackupSection(
    state: SettingsContract.State,
    onAction: (SettingsContract.Action) -> Unit,
    onOpenFailed: (message: Int) -> Unit
) {
    val files = LocalContext.current.contentResolver
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_TYPE)) { uri ->
        if (uri != null) {
            files.open(uri) { openOutputStream(it) }
                ?.let { onAction(SettingsContract.Action.RequestExport(it)) }
                ?: onOpenFailed(R.string.settings_export_error)
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            files.open(uri) { openInputStream(it) }
                ?.let { onAction(SettingsContract.Action.ImportData(it)) }
                ?: onOpenFailed(R.string.settings_import_error)
        }
    }
    SettingsSection(title = stringResource(R.string.settings_data)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { exportLauncher.launch(BACKUP_FILE) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isExporting
            ) {
                Icon(Icons.Default.Upload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.settings_export_data))
            }
            OutlinedButton(
                onClick = { importLauncher.launch(BACKUP_TYPE) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isImporting
            ) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.settings_import_data))
            }
        }
    }
}

/** Открывает файл, выбранный пользователем; null — файла нет или доступ к нему закрыт. */
private fun <S : Closeable> ContentResolver.open(uri: Uri, opener: ContentResolver.(Uri) -> S?): S? = try {
    opener(uri)
} catch (e: IOException) {
    Timber.e(e, "Не удалось открыть файл копии")
    null
} catch (e: SecurityException) {
    Timber.e(e, "Нет доступа к файлу копии")
    null
}
