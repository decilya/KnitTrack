package com.knittrack.app.core.base
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/** JUnit-правило: тестовый главный диспетчер на время теста. */
@OptIn(ExperimentalCoroutinesApi::class)
class CoroutineTestRule(val testDispatcher: TestDispatcher = StandardTestDispatcher()) : TestRule {
    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            Dispatchers.setMain(testDispatcher)
            try { base.evaluate() } finally { Dispatchers.resetMain() }
        }
    }
}
