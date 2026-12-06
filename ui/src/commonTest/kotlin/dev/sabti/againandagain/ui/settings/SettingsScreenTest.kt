package dev.sabti.againandagain.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.sabti.againandagain.core.appearance.Appearance
import dev.sabti.againandagain.core.reminder.ReminderSettings
import dev.sabti.againandagain.ui.text.timeOfDayLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

@OptIn(ExperimentalTestApi::class)
class SettingsScreenTest {
    @Test
    fun storedDelayIsSelectedAndAnotherCanBePicked() = runComposeUiTest {
        val events = mutableListOf<SettingsUiEvent>()
        setContent {
            SettingsScreen(uiState = SettingsUiState(joinDelay = 1.days), onUiEvent = { events += it }, onBack = {})
        }

        onNodeWithTag("delay-24h").assertIsSelected()
        onNodeWithText("6 hours").performClick()
        onNodeWithText("Right away").performClick()

        assertEquals(
            listOf<SettingsUiEvent>(
                SettingsUiEvent.SelectJoinDelay(6.hours),
                SettingsUiEvent.SelectJoinDelay(Duration.ZERO),
            ),
            events,
        )
    }

    @Test
    fun appearanceShowsTheChoiceAndOffersTheOthers() = runComposeUiTest {
        val picked = mutableListOf<Appearance>()
        setContent {
            SettingsScreen(
                uiState = SettingsUiState(),
                onUiEvent = {},
                onBack = {},
                appearance = Appearance.LIGHT,
                onSelectAppearance = { picked += it },
            )
        }

        onNodeWithTag("appearance-light").assertIsSelected()
        onNodeWithText("Dark").performClick()
        onNodeWithText("Same as the system").performClick()

        assertEquals(listOf(Appearance.DARK, Appearance.SYSTEM), picked)
    }

    @Test
    fun withoutRemindersOnThePlatformTheSectionIsHidden() = runComposeUiTest {
        setContent { SettingsScreen(uiState = SettingsUiState(joinDelay = 1.days), onUiEvent = {}, onBack = {}) }

        assertEquals(0, onAllNodesWithText("Daily reminder").fetchSemanticsNodes().size)
    }

    @Test
    fun reminderCanBeTurnedOnAndItsTimePicked() = runComposeUiTest {
        val events = mutableListOf<SettingsUiEvent>()
        val uiState =
            SettingsUiState(joinDelay = 1.days, reminder = ReminderSettings(isEnabled = true, minuteOfDay = 540))
        setContent { SettingsScreen(uiState = uiState, onUiEvent = { events += it }, onBack = {}) }

        onNodeWithText("Daily reminder").assertIsDisplayed()
        onNodeWithTag("reminder-switch").assertIsOn()
        onNodeWithText("09:00").assertIsSelected()
        onNodeWithText("20:00").performClick()
        onNodeWithTag("reminder-switch").performClick()

        assertEquals(
            listOf(SettingsUiEvent.SelectReminderTime(1200), SettingsUiEvent.SetReminderEnabled(false)),
            events,
        )
    }

    @Test
    fun everyReminderTimeIsVisibleOnANarrowScreen() = runComposeUiTest {
        val uiState = SettingsUiState(reminder = ReminderSettings(isEnabled = true))
        setContent {
            Box(Modifier.size(width = 320.dp, height = 1200.dp)) {
                SettingsScreen(uiState = uiState, onUiEvent = {}, onBack = {})
            }
        }

        // Every time wraps inside the 320 dp width instead of hiding off to the right.
        uiState.reminderTimes.forEach { minute ->
            assertTrue(onNodeWithText(timeOfDayLabel(minute)).getBoundsInRoot().right <= 320.dp)
        }
    }

    @Test
    fun refusedPermissionIsExplained() = runComposeUiTest {
        val uiState = SettingsUiState(reminder = ReminderSettings(), isNotificationPermissionDenied = true)
        setContent { SettingsScreen(uiState = uiState, onUiEvent = {}, onBack = {}) }

        onNodeWithText("Notifications are turned off for this app. Allow them in the system settings to get reminders.")
            .assertIsDisplayed()
        assertEquals(0, onAllNodesWithText("09:00").fetchSemanticsNodes().size)
    }
}
