package dev.sabti.againandagain.ui.assistant

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.sabti.againandagain.core.assistant.connect.AssistantApp
import dev.sabti.againandagain.core.assistant.connect.ConnectionStatus
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AssistantAppsScreenTest {
    private val rows = listOf(
        AssistantAppRow(AssistantApp.CLAUDE_DESKTOP, ConnectionStatus.NOT_CONNECTED),
        AssistantAppRow(AssistantApp.CLAUDE_CODE, ConnectionStatus.CONNECTED),
        AssistantAppRow(
            AssistantApp.CODEX,
            ConnectionStatus.OUTDATED,
            message = "Connected. Start a new Codex session.",
        ),
    )

    @Test
    fun eachAppShowsItsStatusAndTheButtonsThatFit() = runComposeUiTest {
        val events = mutableListOf<AssistantAppsUiEvent>()
        setContent {
            AssistantAppsScreen(
                uiState = AssistantAppsUiState(isLoading = false, rows = rows, manualSetup = "{\"mcpServers\":{}}"),
                onUiEvent = { events += it },
                onBack = {},
            )
        }

        inCard(AssistantApp.CLAUDE_DESKTOP, "not connected").assertIsDisplayed()
        inCard(AssistantApp.CLAUDE_CODE, "connected").assertIsDisplayed()
        inCard(AssistantApp.CODEX, "needs update").assertIsDisplayed()
        inCard(AssistantApp.CODEX, "Connected. Start a new Codex session.").assertIsDisplayed()
        onNodeWithTag("manual-setup").assertIsDisplayed()

        inCard(AssistantApp.CLAUDE_DESKTOP, "Connect").performClick()
        inCard(AssistantApp.CLAUDE_CODE, "Disconnect").performClick()
        inCard(AssistantApp.CODEX, "Update").performClick()

        assertEquals(
            listOf(
                AssistantAppsUiEvent.Connect(AssistantApp.CLAUDE_DESKTOP),
                AssistantAppsUiEvent.Disconnect(AssistantApp.CLAUDE_CODE),
                AssistantAppsUiEvent.Connect(AssistantApp.CODEX),
            ),
            events,
        )
    }

    @Test
    fun anAppThatIsNotFoundOffersOnlyTheManualSetup() = runComposeUiTest {
        setContent {
            AssistantAppsScreen(
                uiState = AssistantAppsUiState(
                    isLoading = false,
                    rows = listOf(
                        AssistantAppRow(AssistantApp.CLAUDE_CODE, ConnectionStatus.APP_NOT_FOUND, canConnect = false),
                    ),
                ),
                onUiEvent = {},
                onBack = {},
            )
        }

        inCard(AssistantApp.CLAUDE_CODE, "not found").assertIsDisplayed()
        assertEquals(0, onAllNodesWithText("Connect").fetchSemanticsNodes().size)
    }

    @Test
    fun theBusyAppsButtonsWait() = runComposeUiTest {
        setContent {
            AssistantAppsScreen(
                uiState = AssistantAppsUiState(isLoading = false, rows = rows, busyApp = AssistantApp.CLAUDE_DESKTOP),
                onUiEvent = {},
                onBack = {},
            )
        }

        inCard(AssistantApp.CLAUDE_DESKTOP, "Connect").assertIsNotEnabled()
    }

    private fun androidx.compose.ui.test.ComposeUiTest.inCard(app: AssistantApp, text: String) =
        onNode(hasText(text) and hasAnyAncestor(hasTestTag("assistant-${app.name}")))
}
