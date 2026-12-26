package com.knittrack.app.presentation.feature_settings

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.knittrack.app.BuildConfig
import com.knittrack.app.R
import com.knittrack.app.presentation.ComposeUiTestBase
import org.junit.Assert.assertEquals
import org.junit.Test

/** Раздел «О приложении»: версия и ссылки. */
class AboutSectionTest : ComposeUiTestBase() {

    private val opened = mutableListOf<String>()
    private var failures = 0
    private var versionText = ""
    private var policyText = ""
    private var supportText = ""

    private fun showSection(links: AboutLinks, uriHandler: UriHandler = recordingHandler()) {
        composeRule.setContent {
            versionText = stringResource(R.string.about_version, BuildConfig.VERSION_NAME)
            policyText = stringResource(R.string.about_privacy_policy)
            supportText = stringResource(R.string.about_support)
            CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                AboutSection(links = links, onOpenFailed = { failures++ })
            }
        }
    }

    private fun recordingHandler() = object : UriHandler {
        override fun openUri(uri: String) {
            opened += uri
        }
    }

    /** Политика открывается страницей, поддержка — письмом. */
    @Test
    fun linksOpenPolicyAndMail() {
        showSection(AboutLinks("https://example.com/privacy", "help@example.com"))

        composeRule.onNodeWithText(versionText).assertIsDisplayed()
        composeRule.onNodeWithText(policyText).performClick()
        composeRule.onNodeWithText(supportText).performClick()

        assertEquals(listOf("https://example.com/privacy", "mailto:help@example.com"), opened)
    }

    /** Незаданный адрес не показывается пустой кнопкой. */
    @Test
    fun missingLinksAreHidden() {
        showSection(AboutLinks(privacyPolicyUrl = "", supportEmail = ""))

        composeRule.onNodeWithText(policyText).assertDoesNotExist()
        composeRule.onNodeWithText(supportText).assertDoesNotExist()
    }

    /** Почтового приложения нет: экран узнаёт об этом и не падает. */
    @Test
    fun missingMailAppIsReported() {
        showSection(
            AboutLinks(privacyPolicyUrl = "", supportEmail = "help@example.com"),
            uriHandler = object : UriHandler {
                override fun openUri(uri: String) = throw IllegalArgumentException(uri)
            }
        )

        composeRule.onNodeWithText(supportText).performClick()

        assertEquals(1, failures)
    }
}
