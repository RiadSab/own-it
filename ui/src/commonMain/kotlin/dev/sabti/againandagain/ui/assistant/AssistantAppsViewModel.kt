package dev.sabti.againandagain.ui.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sabti.againandagain.core.assistant.connect.AssistantApp
import dev.sabti.againandagain.core.assistant.connect.AssistantConnections
import dev.sabti.againandagain.core.assistant.connect.ConnectProblem
import dev.sabti.againandagain.core.assistant.connect.ConnectResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Shows where each assistant app stands and connects or disconnects it on request (D-084). */
class AssistantAppsViewModel(private val connections: AssistantConnections) : ViewModel() {
    private val _uiState = MutableStateFlow(AssistantAppsUiState(manualSetup = connections.manualSetup))
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch { reload() }
    }

    /** Handles the screen's buttons, one app at a time. */
    fun onUiEvent(event: AssistantAppsUiEvent) {
        if (_uiState.value.busyApp != null) return
        val app = when (event) {
            is AssistantAppsUiEvent.Connect -> event.app
            is AssistantAppsUiEvent.Disconnect -> event.app
        }
        _uiState.update { it.copy(busyApp = app) }
        viewModelScope.launch {
            val result = when (event) {
                is AssistantAppsUiEvent.Connect -> connections.connect(app)
                is AssistantAppsUiEvent.Disconnect -> connections.disconnect(app)
            }
            reload(messageFor = app, message = message(app, result, connected = event is AssistantAppsUiEvent.Connect))
        }
    }

    private suspend fun reload(messageFor: AssistantApp? = null, message: String? = null) {
        val previous = _uiState.value.rows.associateBy { it.app }
        val rows = connections.connections().map { connection ->
            AssistantAppRow(
                app = connection.app,
                status = connection.status,
                canConnect = connection.canConnect,
                message = if (connection.app == messageFor) message else previous[connection.app]?.message,
            )
        }
        _uiState.update { it.copy(isLoading = false, rows = rows, busyApp = null) }
    }

    private fun message(app: AssistantApp, result: ConnectResult, connected: Boolean): String = when (result) {
        ConnectResult.Done -> if (connected) {
            when (app) {
                AssistantApp.CLAUDE_DESKTOP -> "Connected. Quit Claude Desktop completely and open it again."
                AssistantApp.CLAUDE_CODE -> "Connected. Start a new Claude Code session."
                AssistantApp.CODEX -> "Connected. Start a new Codex session or ChatGPT desktop task."
            }
        } else {
            "Disconnected. Restart ${app.label} to stop using the wheel."
        }

        is ConnectResult.Failed -> when (result.problem) {
            ConnectProblem.UNREADABLE_CONFIG ->
                "Couldn't read the app's settings file safely, so nothing changed. Use the setup below instead."

            ConnectProblem.WRITE_FAILED -> "Couldn't save the app's settings file, so nothing changed."

            ConnectProblem.COMMAND_FAILED -> "The claude command didn't succeed. Use the setup below instead."
        }
    }
}
