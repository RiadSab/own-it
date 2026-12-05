package dev.sabti.againandagain.ui.assistant

import dev.sabti.againandagain.core.assistant.connect.AssistantApp
import dev.sabti.againandagain.core.assistant.connect.AssistantConnection
import dev.sabti.againandagain.core.assistant.connect.AssistantConnections
import dev.sabti.againandagain.core.assistant.connect.ConnectProblem
import dev.sabti.againandagain.core.assistant.connect.ConnectResult
import dev.sabti.againandagain.core.assistant.connect.ConnectionStatus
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
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class AssistantAppsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val connections = FakeConnections()

    @BeforeTest
    fun setMain() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun resetMain() {
        Dispatchers.resetMain()
    }

    @Test
    fun theStatusOfEachAppIsLoaded() = runTest(dispatcher) {
        val viewModel = AssistantAppsViewModel(connections)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isLoading)
        assertEquals(AssistantApp.entries, state.rows.map { it.app })
        assertEquals("{ setup }", state.manualSetup)
    }

    @Test
    fun connectingUpdatesTheStatusAndSaysWhatToRestart() = runTest(dispatcher) {
        val viewModel = AssistantAppsViewModel(connections)
        advanceUntilIdle()

        viewModel.onUiEvent(AssistantAppsUiEvent.Connect(AssistantApp.CLAUDE_DESKTOP))
        advanceUntilIdle()

        val row = viewModel.uiState.value.rows.single { it.app == AssistantApp.CLAUDE_DESKTOP }
        assertEquals(ConnectionStatus.CONNECTED, row.status)
        assertEquals("Connected. Quit Claude Desktop completely and open it again.", row.message)
        assertNull(viewModel.uiState.value.busyApp)
        assertNull(viewModel.uiState.value.rows.single { it.app == AssistantApp.CODEX }.message)
    }

    @Test
    fun aFailureLeavesTheStatusAndPointsToTheManualSetup() = runTest(dispatcher) {
        connections.result = ConnectResult.Failed(ConnectProblem.UNREADABLE_CONFIG)
        val viewModel = AssistantAppsViewModel(connections)
        advanceUntilIdle()

        viewModel.onUiEvent(AssistantAppsUiEvent.Connect(AssistantApp.CODEX))
        advanceUntilIdle()

        val row = viewModel.uiState.value.rows.single { it.app == AssistantApp.CODEX }
        assertEquals(ConnectionStatus.NOT_CONNECTED, row.status)
        assertEquals(
            "Couldn't read the app's settings file safely, so nothing changed. Use the setup below instead.",
            row.message,
        )
    }

    @Test
    fun disconnectingSaysToRestartTheApp() = runTest(dispatcher) {
        connections.statuses[AssistantApp.CLAUDE_CODE] = ConnectionStatus.CONNECTED
        val viewModel = AssistantAppsViewModel(connections)
        advanceUntilIdle()

        viewModel.onUiEvent(AssistantAppsUiEvent.Disconnect(AssistantApp.CLAUDE_CODE))
        advanceUntilIdle()

        val row = viewModel.uiState.value.rows.single { it.app == AssistantApp.CLAUDE_CODE }
        assertEquals(ConnectionStatus.NOT_CONNECTED, row.status)
        assertEquals("Disconnected. Restart Claude Code to stop using the wheel.", row.message)
    }

    private class FakeConnections : AssistantConnections {
        val statuses = AssistantApp.entries.associateWith { ConnectionStatus.NOT_CONNECTED }.toMutableMap()
        var result: ConnectResult = ConnectResult.Done

        override val manualSetup = "{ setup }"

        override suspend fun connections() = statuses.map { (app, status) -> AssistantConnection(app, status) }

        override suspend fun connect(app: AssistantApp): ConnectResult = result.also {
            if (it == ConnectResult.Done) statuses[app] = ConnectionStatus.CONNECTED
        }

        override suspend fun disconnect(app: AssistantApp): ConnectResult = result.also {
            if (it == ConnectResult.Done) statuses[app] = ConnectionStatus.NOT_CONNECTED
        }
    }
}
