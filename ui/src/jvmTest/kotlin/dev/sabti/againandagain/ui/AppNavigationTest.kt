package dev.sabti.againandagain.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.sabti.againandagain.ui.editor.CardDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlin.test.Test
import kotlin.time.Duration

@OptIn(ExperimentalTestApi::class)
class AppNavigationTest {
    @Test
    fun sharedContentOpensTheEditorFilledIn() = runComposeUiTest {
        TestWheel(Dispatchers.IO).use { testWheel ->
            val dependencies =
                AppDependencies(testWheel.wheel, refreshSignals = emptyFlow(), utcOffset = { Duration.ZERO })
            val shares = Channel<CardDraft>(Channel.BUFFERED)
            setContent { App(dependencies, sharedDrafts = shares.receiveAsFlow()) }

            shares.trySend(CardDraft(topic = "Spring docs", sourceUrl = "https://docs.spring.io/tx.html"))

            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("New card").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Spring docs").assertIsDisplayed()
            onNodeWithText("https://docs.spring.io/tx.html").assertIsDisplayed()
        }
    }

    @Test
    fun screensOpenFromTheWheelAndLeadBackToIt() = runComposeUiTest {
        TestWheel(Dispatchers.IO).use { testWheel ->
            val dependencies =
                AppDependencies(testWheel.wheel, refreshSignals = emptyFlow(), utcOffset = { Duration.ZERO })
            setContent { App(dependencies) }

            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Your wheel starts here.").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("Settings").performClick()
            onNodeWithText("A new card joins the wheel").assertIsDisplayed()
            onNodeWithText("Back").performClick()
            onNodeWithText("Your wheel starts here.").assertIsDisplayed()

            onNodeWithText("Add card").performClick()
            onNodeWithText("New card").assertIsDisplayed()
            onNodeWithText("Cancel").performClick()
            onNodeWithText("Your wheel starts here.").assertIsDisplayed()
        }
    }
}
