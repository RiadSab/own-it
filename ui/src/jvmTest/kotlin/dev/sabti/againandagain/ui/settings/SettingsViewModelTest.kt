package dev.sabti.againandagain.ui.settings

import dev.sabti.againandagain.ui.TestWheel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val testWheel = TestWheel(dispatcher)

    @BeforeTest
    fun setMain() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        testWheel.close()
    }

    @Test
    fun pickedDelayIsStoredForEveryProcess() = runTest(dispatcher) {
        val viewModel = SettingsViewModel(testWheel.wheel)
        advanceUntilIdle()
        assertEquals(1.days, viewModel.uiState.value.joinDelay)

        viewModel.selectJoinDelay(6.hours)
        advanceUntilIdle()

        assertEquals(6.hours, viewModel.uiState.value.joinDelay)
        assertEquals(6.hours, testWheel.wheel.joinDelay())
        assertEquals(testWheel.now + 6.hours, testWheel.wheel.find(testWheel.add("SQL"))?.joinsWheelAt)
    }
}
