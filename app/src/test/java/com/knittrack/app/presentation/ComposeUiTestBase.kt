package com.knittrack.app.presentation

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import org.junit.Rule
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/**
 * Базовый класс Compose UI-тестов на JVM (Robolectric).
 *
 * `createComposeRule` запускает [ComponentActivity], которой нет в манифесте
 * приложения. Подключать для этого `ui-test-manifest` нельзя: через
 * `testImplementation` он не попадает в манифест unit-тестов, а через
 * `debugImplementation` ломает прогон release-варианта. Поэтому активность
 * регистрируется в Robolectric `PackageManager` правилом [ActivityRegistrationRule],
 * которое по `order` выполняется раньше [composeRule].
 *
 * Тексты в тестах берите из ресурсов (`stringResource` внутри `setContent`), а не
 * литералами: другие тесты (например, на `LocaleService`) могут оставить в JVM другую
 * локаль по умолчанию.
 */
@RunWith(RobolectricTestRunner::class)
abstract class ComposeUiTestBase {

    @get:Rule(order = 0)
    val activityRegistration = ActivityRegistrationRule()

    @get:Rule(order = 1)
    val composeRule: AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity> =
        createAndroidComposeRule<ComponentActivity>()

    /** Регистрирует [ComponentActivity] в Robolectric до запуска Compose-правила. */
    class ActivityRegistrationRule : TestWatcher() {
        override fun starting(description: Description) {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager)
                .addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }
}
