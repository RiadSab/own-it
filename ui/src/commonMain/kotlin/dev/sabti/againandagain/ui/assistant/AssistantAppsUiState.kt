package dev.sabti.againandagain.ui.assistant

import dev.sabti.againandagain.core.assistant.connect.AssistantApp
import dev.sabti.againandagain.core.assistant.connect.ConnectionStatus

/**
 * The assistant apps screen.
 *
 * @property busyApp the app being connected or disconnected; its buttons wait until it is done.
 * @property manualSetup the configuration block for other MCP clients.
 */
data class AssistantAppsUiState(
    val isLoading: Boolean = true,
    val rows: List<AssistantAppRow> = emptyList(),
    val busyApp: AssistantApp? = null,
    val manualSetup: String = "",
)

/**
 * One assistant app.
 *
 * @property message what happened after the last Connect or Disconnect, such as the restart it needs.
 */
data class AssistantAppRow(
    val app: AssistantApp,
    val status: ConnectionStatus,
    val canConnect: Boolean = true,
    val message: String? = null,
)

/** What the user does on the assistant apps screen. */
sealed interface AssistantAppsUiEvent {
    /** Adds the wheel to [app], or updates an older entry. */
    data class Connect(val app: AssistantApp) : AssistantAppsUiEvent

    /** Removes the wheel from [app]. */
    data class Disconnect(val app: AssistantApp) : AssistantAppsUiEvent
}
