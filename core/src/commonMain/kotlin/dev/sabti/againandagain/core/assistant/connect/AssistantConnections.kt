package dev.sabti.againandagain.core.assistant.connect

/** Connects assistant apps on this computer to the wheel's MCP server, where the platform can (D-084). */
interface AssistantConnections {
    /** A configuration block that other MCP clients can use to start the wheel. */
    val manualSetup: String

    /** Reads where each assistant app stands. */
    suspend fun connections(): List<AssistantConnection>

    /** Makes [app] start the wheel with this app's current command, replacing an older entry. */
    suspend fun connect(app: AssistantApp): ConnectResult

    /** Removes the wheel from [app]'s configuration and leaves its other servers alone. */
    suspend fun disconnect(app: AssistantApp): ConnectResult
}

/**
 * Where one assistant app stands.
 *
 * @property canConnect whether this app can change the connection itself; when it cannot, the user follows
 * [AssistantConnections.manualSetup].
 */
data class AssistantConnection(val app: AssistantApp, val status: ConnectionStatus, val canConnect: Boolean = true)

/** The outcome of connecting or disconnecting an assistant app. */
sealed interface ConnectResult {
    /** The configuration now says what was asked. */
    data object Done : ConnectResult

    /** Nothing was changed, for the [problem] given. */
    data class Failed(val problem: ConnectProblem) : ConnectResult
}

/** Why a connection could not be changed. */
enum class ConnectProblem {
    /** The configuration file is not in a format this app can edit safely. */
    UNREADABLE_CONFIG,

    /** The configuration file could not be written. */
    WRITE_FAILED,

    /** The app's own command, such as `claude`, was not found or failed. */
    COMMAND_FAILED,
}
