package com.knittrack.app.presentation.feature_settings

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
import com.knittrack.app.presentation.common.openForWriting

private const val BACKUP_FILE = "knittrack_backup.json"
private const val BACKUP_TYPE = "application/json"

/** Android 8 и 9 не знают расширения `.json` и считают копию файлом неизвестного типа. */
private val IMPORT_TYPES = arrayOf(BACKUP_TYPE, "application/octet-stream", "text/plain")

/** Копия данных: сохранить в файл и загрузить из файла. */
@Composable
internal fun BackupSection(
    state: SettingsContract.State,
    onAction: (SettingsContract.Action) -> Unit
) {
    val files = LocalContext.current.contentResolver
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_TYPE)) { uri ->
        if (uri != null) onAction(SettingsContract.Action.RequestExport { files.openForWriting(uri) })
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onAction(SettingsContract.Action.ImportData { files.openInputStream(uri) })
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
                onClick = { importLauncher.launch(IMPORT_TYPES) },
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
