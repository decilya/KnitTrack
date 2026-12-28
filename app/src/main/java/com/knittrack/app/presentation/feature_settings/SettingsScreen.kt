package com.knittrack.app.presentation.feature_settings

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knittrack.app.R
import com.knittrack.app.domain.entity.ThemeMode
import com.knittrack.app.presentation.common.BackTopBar
import com.knittrack.app.presentation.common.LoadingView
import com.knittrack.app.presentation.common.RadioRow

/** Настройки приложения. Файлы копии открывает экран, а закрывает ViewModel, когда операция закончилась. */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Toast, а не Snackbar: после импорта с другим языком экран пересоздаётся, и Snackbar исчез бы с ним.
    val showMessage: (Int) -> Unit = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is SettingsContract.Effect.ShowMessage -> showMessage(effect.messageRes)
            }
        }
    }

    Scaffold(
        topBar = { BackTopBar(onBack = onNavigateBack, title = { Text(stringResource(R.string.settings_title)) }) }
    ) { padding ->
        if (state.isLoading) {
            LoadingView(Modifier.padding(padding))
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding)
                    .verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                PreferenceSections(state, viewModel::onAction)
                PrivacySection(state.crashReportsEnabled, viewModel::onAction)
                BackupSection(state, viewModel::onAction, showMessage)
                HorizontalDivider(thickness = 0.5.dp)
                AboutSection(links = aboutLinks(), onOpenFailed = { showMessage(R.string.about_open_failed) })
            }
        }
    }
}

/** Тема, язык, счётчик и редактор схем. */
@Composable
private fun PreferenceSections(state: SettingsContract.State, onAction: (SettingsContract.Action) -> Unit) {
    SettingsSection(title = stringResource(R.string.settings_appearance)) {
        ThemeMode.entries.forEach { mode ->
            RadioRow(stringResource(mode.labelRes()), selected = state.themeMode == mode) {
                onAction(SettingsContract.Action.ChangeThemeMode(mode))
            }
        }
    }
    HorizontalDivider(thickness = 0.5.dp)
    if (state.supportedLanguages.isNotEmpty()) {
        SettingsSection(title = stringResource(R.string.settings_language)) {
            state.supportedLanguages.forEach { language ->
                RadioRow(language.displayName, selected = state.currentLanguage == language.code) {
                    onAction(SettingsContract.Action.ChangeLanguage(language.code))
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp)
    }
    SettingsSection(title = stringResource(R.string.settings_counter)) {
        SwitchRow(R.string.settings_haptics, state.hapticsEnabled) {
            onAction(SettingsContract.Action.ToggleHaptics(it))
        }
        SwitchRow(R.string.settings_keep_screen_on, state.keepScreenOn) {
            onAction(SettingsContract.Action.ToggleKeepScreenOn(it))
        }
    }
    HorizontalDivider(thickness = 0.5.dp)
    SettingsSection(title = stringResource(R.string.settings_pattern_editor)) {
        SwitchRow(R.string.settings_legend_add_button, state.legendAddButtonVisible) {
            onAction(SettingsContract.Action.ToggleLegendAddButton(it))
        }
    }
    HorizontalDivider(thickness = 0.5.dp)
}

/** Что приложение отправляет в интернет. */
@Composable
private fun PrivacySection(crashReportsEnabled: Boolean, onAction: (SettingsContract.Action) -> Unit) {
    SettingsSection(title = stringResource(R.string.settings_privacy)) {
        SwitchRow(R.string.settings_crash_reports, crashReportsEnabled) {
            onAction(SettingsContract.Action.ToggleCrashReports(it))
        }
    }
    HorizontalDivider(thickness = 0.5.dp)
}

/** Переиспользуемая секция настроек с заголовком. */
@Composable
internal fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        content()
    }
}

/** Подпись режима темы. */
@StringRes
private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.settings_theme_system
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.DARK -> R.string.settings_theme_dark
}

/** Настройка с переключателем; длинная подпись переносится и не сдвигает его за край. */
@Composable
private fun SwitchRow(@StringRes label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f).padding(end = 16.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
