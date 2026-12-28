package com.knittrack.app

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import com.knittrack.app.core.localization.LocaleService
import com.knittrack.app.data.local.PatternDao
import com.knittrack.app.data.local.StarterPatternTranslator
import com.knittrack.app.data.local.entity.PatternEntity
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import javax.inject.Inject

/** Язык приложения целиком: русский телефон, настоящий первый экран и настоящая база. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "ru")
class MainActivityLanguageTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createEmptyComposeRule()

    @Inject
    lateinit var localeService: LocaleService

    @Inject
    lateinit var translator: StarterPatternTranslator

    @Inject
    lateinit var patternDao: PatternDao

    private val phoneLocale = Locale.getDefault()
    private val background = CoroutineScope(Dispatchers.Default)

    /** Запускает то же, что и приложение при старте. */
    @Before
    fun startApp() {
        hiltRule.inject()
        runBlocking { localeService.ensureLanguageInitialized() }
        background.launch { translator.follow() }
    }

    /** Возвращает локаль: она общая для всех тестов в JVM. */
    @After
    fun stopApp() {
        background.cancel()
        Locale.setDefault(phoneLocale)
    }

    /** Первый экран открывается на английском, а «Русский» в меню переводит его сразу. */
    @Test
    fun firstScreenIsEnglishAndSwitchesToRussian() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("Settings")

            composeRule.onNodeWithText("EN").performClick()
            composeRule.onNodeWithText("Русский").performClick()

            waitFor("Настройки")
            composeRule.waitUntil(TIMEOUT) { composeRule.onAllNodes(hasText("RU")).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    /** Готовые схемы переводятся вместе с приложением, а названная пользователем остаётся. */
    @Test
    fun starterPatternsFollowLanguageUnlessRenamed() = runBlocking {
        val rib = waitForPattern("Rib 2×2")
        val seed = waitForPattern("Seed stitch")
        patternDao.updatePattern(seed.copy(name = "Шапка"))

        localeService.setLanguage("ru")

        assertEquals(rib.uuid, waitForPattern("Резинка 2×2").uuid)
        assertEquals(seed.uuid, waitForPattern("Шапка").uuid)
    }

    private fun waitFor(description: String) = composeRule.waitUntil(TIMEOUT) {
        composeRule.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()
    }

    private suspend fun waitForPattern(name: String): PatternEntity = withTimeout(TIMEOUT) {
        patternDao.getAllPatternsFlow().first { patterns -> patterns.any { it.name == name } }.first { it.name == name }
    }

    private companion object {
        const val TIMEOUT = 20_000L
    }
}
