package dev.sabti.againandagain.ui.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

@OptIn(ExperimentalTestApi::class)
class SettingsScreenTest {
    @Test
    fun storedDelayIsSelectedAndAnotherCanBePicked() = runComposeUiTest {
        val picked = mutableListOf<Duration>()
        setContent {
            SettingsScreen(uiState = SettingsUiState(joinDelay = 1.days), onSelectJoinDelay = {
                picked += it
            }, onBack = {})
        }

        onNodeWithTag("delay-24h").assertIsSelected()
        onNodeWithText("6 hours").performClick()
        onNodeWithText("Right away").performClick()

        assertEquals(listOf(6.hours, Duration.ZERO), picked)
    }
}
