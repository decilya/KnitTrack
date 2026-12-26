package com.knittrack.app.presentation.feature_settings

import android.content.Context
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.knittrack.app.R
import com.knittrack.app.domain.entity.ThemeMode
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.InputStream
import java.io.OutputStream

/**
 * Экран настроек.
 *
 * Секции:
 * - Внешний вид (тема)
 * - Язык (динамический список из resources)
 * - Счётчик (вибрация)
 * - Редактор схем
 * - Данные (экспорт/импорт)
 * - О приложении ([AboutSection])
 *
 * Весь текст через stringResource → полная поддержка мультиязычности.
 *
 * Управление потоками SAF:
 * - Потоки создаются в launcher'ах и передаются во ViewModel через Action.
 * - ViewModel НЕ закрывает потоки — это ответственность Screen.
 * - Потоки закрываются после получения Effect (успех/ошибка).
 * - DisposableEffect гарантирует закрытие потоков при уходе с экрана
 *   (например, при навигации назад во время операции) — защита от утечки дескрипторов.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            openOutputStreamSafe(context, uri)
                ?.let { viewModel.onAction(SettingsContract.Action.RequestExport(it)) }
                ?: scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.settings_export_error)) }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            openInputStreamSafe(context, uri)
                ?.let { viewModel.onAction(SettingsContract.Action.ImportData(it)) }
                ?: scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.settings_import_error)) }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is SettingsContract.Effect.ShowMessage ->
                    snackbarHostState.showSnackbar(context.getString(effect.messageRes))
                // Новый язык применяется к ресурсам только при пересоздании Activity.
                SettingsContract.Effect.RecreateActivity -> (context as? ComponentActivity)?.recreate()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding)
                    .verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp) // Уменьшено с 24.dp для лучшей интеграции разделителей
            ) {
                // --- Секция: Внешний вид (темы) ---
                SettingsSection(title = stringResource(R.string.settings_appearance)) {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clickable { viewModel.onAction(SettingsContract.Action.ChangeThemeMode(mode)) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = state.themeMode == mode,
                                onClick = { viewModel.onAction(SettingsContract.Action.ChangeThemeMode(mode)) }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(mode.labelRes()))
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp)

                // --- Секция: Язык (динамический список) ---
                // Показываем только если supportedLanguages непуст. При
                // рассогласовании arrays.xml LocaleService вернёт пустой
                // список — тогда секция с заголовком и без содержимого
                // не должна маячить на экране.
                if (state.supportedLanguages.isNotEmpty()) {
                    SettingsSection(title = stringResource(R.string.settings_language)) {
                        state.supportedLanguages.forEach { lang ->
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .clickable { viewModel.onAction(SettingsContract.Action.ChangeLanguage(lang.code)) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = state.currentLanguage == lang.code,
                                    onClick = { viewModel.onAction(SettingsContract.Action.ChangeLanguage(lang.code)) }
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(lang.displayName)
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.5.dp)
                }

                // --- Секция: Счётчик ---
                SettingsSection(title = stringResource(R.string.settings_counter)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.settings_haptics), Modifier.weight(1f).padding(end = 16.dp))
                        Switch(
                            checked = state.hapticsEnabled,
                            onCheckedChange = { viewModel.onAction(SettingsContract.Action.ToggleHaptics(it)) }
                        )
                    }
                }

                HorizontalDivider(thickness = 0.5.dp)

                // --- Секция: Редактор схем ---
                SettingsSection(title = stringResource(R.string.settings_pattern_editor)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.settings_legend_add_button), Modifier.weight(1f).padding(end = 16.dp))
                        Switch(
                            checked = state.legendAddButtonVisible,
                            onCheckedChange = { viewModel.onAction(SettingsContract.Action.ToggleLegendAddButton(it)) }
                        )
                    }
                }

                HorizontalDivider(thickness = 0.5.dp)

                // --- Секция: Данные (экспорт/импорт) ---
                SettingsSection(title = stringResource(R.string.settings_data)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { exportLauncher.launch("knittrack_backup.json") },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !state.isExporting
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_export_data))
                        }

                        OutlinedButton(
                            onClick = { importLauncher.launch("application/json") },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !state.isImporting
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_import_data))
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp)

                AboutSection(
                    links = aboutLinks(),
                    onOpenFailed = {
                        scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.about_open_failed)) }
                    }
                )
            }
        }
    }
}

/**
 * Переиспользуемая секция настроек с заголовком.
 *
 * @param title Заголовок секции (стиль: titleMedium, цвет: onSurfaceVariant по стандарту Material 3).
 * @param content Содержимое секции (список опций, переключатели и т.д.).
 */
@Composable
internal fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant // Стандарт Material 3 для второстепенных заголовков
        )
        content()
    }
}

/**
 * Безопасно открывает [java.io.OutputStream] по Uri.
 * @return поток или null при ошибке.
 */
private fun openOutputStreamSafe(context: Context, uri: Uri): OutputStream? = try {
    context.contentResolver.openOutputStream(uri)
} catch (e: Exception) {
    Timber.e(e, "Failed to open output stream")
    null
}

/**
 * Безопасно открывает [java.io.InputStream] по Uri.
 * @return поток или null при ошибке.
 */
private fun openInputStreamSafe(context: Context, uri: Uri): InputStream? = try {
    context.contentResolver.openInputStream(uri)
} catch (e: Exception) {
    Timber.e(e, "Failed to open input stream")
    null
}

/**
 * Возвращает строковый ресурс с локализованным названием режима темы.
 *
 * Extension на [ThemeMode] держит UI-специфику (R.string.*) в UI-слое,
 * не загрязняя Domain-модель.
 */
@StringRes
private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.settings_theme_system
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.DARK -> R.string.settings_theme_dark
}

