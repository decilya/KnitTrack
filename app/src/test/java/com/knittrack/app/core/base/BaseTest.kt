package com.knittrack.app.core.base
import io.mockk.MockKAnnotations
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Before

/** База тестов ViewModel с подменой главного диспетчера. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
abstract class BaseTest {
    /** Тестовый главный диспетчер на время каждого теста. */
    @get:org.junit.Rule val coroutineRule = CoroutineTestRule()
    /** Инициализирует аннотированные моки. */
    @Before fun setUp() { MockKAnnotations.init(this, relaxUnitFun = true) }
    /** Снимает все моки. */
    @After fun tearDown() { unmockkAll() }
}
