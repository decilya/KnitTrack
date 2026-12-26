package com.knittrack.app.presentation.feature_settings

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import com.knittrack.app.BuildConfig
import com.knittrack.app.R
import timber.log.Timber

/**
 * Куда ведёт раздел «О приложении». Пока адрес не задан, его строки на экране нет.
 *
 * @property privacyPolicyUrl Страница политики конфиденциальности.
 * @property supportEmail Почта поддержки.
 */
internal data class AboutLinks(val privacyPolicyUrl: String, val supportEmail: String)

/** Адреса из ресурсов приложения. */
@Composable
internal fun aboutLinks(): AboutLinks = AboutLinks(
    privacyPolicyUrl = stringResource(R.string.privacy_policy_url),
    supportEmail = stringResource(R.string.support_email)
)

/**
 * Раздел «О приложении»: версия, политика конфиденциальности и почта поддержки.
 *
 * @param links Адреса политики и поддержки.
 * @param onOpenFailed На телефоне нет приложения, которое откроет адрес.
 */
@Composable
internal fun AboutSection(links: AboutLinks, onOpenFailed: () -> Unit) {
    SettingsSection(title = stringResource(R.string.settings_about)) {
        Column {
            Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME))
            if (links.privacyPolicyUrl.isNotBlank()) {
                LinkButton(stringResource(R.string.about_privacy_policy), links.privacyPolicyUrl, onOpenFailed)
            }
            if (links.supportEmail.isNotBlank()) {
                LinkButton(stringResource(R.string.about_support), "mailto:${links.supportEmail}", onOpenFailed)
            }
        }
    }
}

@Composable
private fun LinkButton(text: String, uri: String, onOpenFailed: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    TextButton(onClick = {
        try {
            uriHandler.openUri(uri)
        } catch (e: IllegalArgumentException) {
            Timber.w(e, "Нет приложения для адреса")
            onOpenFailed()
        }
    }) { Text(text) }
}
