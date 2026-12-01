package dev.sabti.againandagain.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import kotlin.test.Test
import kotlin.time.Duration

@OptIn(ExperimentalTestApi::class)
class AppNavigationTest {
    @Test
    fun screensOpenFromTheWheelAndLeadBackToIt() = runComposeUiTest {
        TestWheel(Dispatchers.IO).use { testWheel ->
            val dependencies =
                AppDependencies(testWheel.wheel, refreshSignals = emptyFlow(), utcOffset = { Duration.ZERO })
            setContent { App(dependencies) }

            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Nothing to revise now.").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("Settings").performClick()
            onNodeWithText("A new card joins the wheel").assertIsDisplayed()
            onNodeWithText("Back").performClick()
            onNodeWithText("Nothing to revise now.").assertIsDisplayed()

            onNodeWithText("Add card").performClick()
            onNodeWithText("New card").assertIsDisplayed()
            onNodeWithText("Cancel").performClick()
            onNodeWithText("Nothing to revise now.").assertIsDisplayed()
        }
    }
}
