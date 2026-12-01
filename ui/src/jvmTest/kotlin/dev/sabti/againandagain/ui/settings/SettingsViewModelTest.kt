package dev.sabti.againandagain.ui.settings

import dev.sabti.againandagain.core.reminder.ReminderSettings
import dev.sabti.againandagain.ui.Reminders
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
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val testWheel = TestWheel(dispatcher)
    private val reminders = FakeReminders()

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

        viewModel.onUiEvent(SettingsUiEvent.SelectJoinDelay(6.hours))
        advanceUntilIdle()

        assertEquals(6.hours, viewModel.uiState.value.joinDelay)
        assertEquals(6.hours, testWheel.wheel.joinDelay())
        assertEquals(testWheel.now + 6.hours, testWheel.wheel.find(testWheel.add("SQL"))?.joinsWheelAt)
    }

    @Test
    fun withoutRemindersOnThePlatformNoReminderIsShown() = runTest(dispatcher) {
        val viewModel = SettingsViewModel(testWheel.wheel, reminders = null)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.reminder)
    }

    @Test
    fun turningTheReminderOnAsksForThePermissionThenSchedulesIt() = runTest(dispatcher) {
        val viewModel = SettingsViewModel(testWheel.wheel, reminders)
        advanceUntilIdle()
        assertEquals(ReminderSettings(), viewModel.uiState.value.reminder)

        viewModel.onUiEvent(SettingsUiEvent.SetReminderEnabled(true))
        advanceUntilIdle()

        assertEquals(1, reminders.permissionRequests)
        val enabled = ReminderSettings(isEnabled = true, minuteOfDay = 540)
        assertEquals(listOf(enabled), reminders.scheduled)
        assertEquals(enabled, viewModel.uiState.value.reminder)
        assertEquals(enabled, testWheel.wheel.reminderSettings())
    }

    @Test
    fun refusedPermissionKeepsTheReminderOff() = runTest(dispatcher) {
        reminders.isPermissionGiven = false
        val viewModel = SettingsViewModel(testWheel.wheel, reminders)
        advanceUntilIdle()

        viewModel.onUiEvent(SettingsUiEvent.SetReminderEnabled(true))
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isNotificationPermissionDenied)
        assertFalse(viewModel.uiState.value.reminder?.isEnabled ?: true)
        assertEquals(emptyList(), reminders.scheduled)
        assertFalse(testWheel.wheel.reminderSettings().isEnabled)
    }

    @Test
    fun newTimeReschedulesTheReminderAndTurningItOffCancelsIt() = runTest(dispatcher) {
        val viewModel = SettingsViewModel(testWheel.wheel, reminders)
        advanceUntilIdle()
        viewModel.onUiEvent(SettingsUiEvent.SetReminderEnabled(true))
        advanceUntilIdle()

        viewModel.onUiEvent(SettingsUiEvent.SelectReminderTime(20 * 60))
        viewModel.onUiEvent(SettingsUiEvent.SetReminderEnabled(false))
        advanceUntilIdle()

        assertEquals(
            listOf(
                ReminderSettings(isEnabled = true, minuteOfDay = 540),
                ReminderSettings(isEnabled = true, minuteOfDay = 1200),
                ReminderSettings(isEnabled = false, minuteOfDay = 1200),
            ),
            reminders.scheduled,
        )
        assertEquals(ReminderSettings(isEnabled = false, minuteOfDay = 1200), testWheel.wheel.reminderSettings())
    }

    private class FakeReminders : Reminders {
        var isPermissionGiven = true
        var permissionRequests = 0
        val scheduled = mutableListOf<ReminderSettings>()

        override suspend fun requestPermission(): Boolean {
            permissionRequests++
            return isPermissionGiven
        }

        override fun schedule(settings: ReminderSettings) {
            scheduled += settings
        }
    }
}
