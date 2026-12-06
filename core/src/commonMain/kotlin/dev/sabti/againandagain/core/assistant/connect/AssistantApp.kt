package dev.sabti.againandagain.core.assistant.connect

import dev.sabti.againandagain.core.AppInfo

/**
 * An assistant app that can start the wheel's MCP server on this computer (D-084).
 *
 * @property label the name the settings show.
 */
enum class AssistantApp(val label: String) {
    /** Claude Desktop, configured through `claude_desktop_config.json`. */
    CLAUDE_DESKTOP("Claude Desktop"),

    /** Claude Code in the terminal and in Code sessions, configured through its `claude mcp` command. */
    CLAUDE_CODE("Claude Code"),

    /** The Codex CLI, its IDE extension and the ChatGPT desktop app, which share Codex's `config.toml`. */
    CODEX("Codex and the ChatGPT desktop app"),
}

/** Where an assistant app stands with the wheel's MCP server. */
enum class ConnectionStatus {
    /** The app is not installed, or not where it is usually found. */
    APP_NOT_FOUND,

    /** The app is installed and does not start the wheel. */
    NOT_CONNECTED,

    /** The app starts the wheel with this app's current command. */
    CONNECTED,

    /** The app starts the wheel with another command, for example from before the app moved or was rebuilt. */
    OUTDATED,
}

/**
 * Compares what an app's configuration starts, [current], with what this app would write, [wanted].
 *
 * An existing entry counts even when the app was not found, so a connection is never hidden. [hasLegacyEntry] tells
 * whether the configuration still has an entry under [AppInfo.LEGACY_TECHNICAL_NAME].
 */
fun connectionStatus(
    isAppFound: Boolean,
    current: ServerLaunch?,
    wanted: ServerLaunch,
    hasLegacyEntry: Boolean = false,
): ConnectionStatus = when {
    current == wanted && !hasLegacyEntry -> ConnectionStatus.CONNECTED

    // An entry under the legacy name (D-095) needs Update, which replaces it.
    current != null || hasLegacyEntry -> ConnectionStatus.OUTDATED

    isAppFound -> ConnectionStatus.NOT_CONNECTED

    else -> ConnectionStatus.APP_NOT_FOUND
}

/**
 * How an assistant app starts the wheel's MCP server.
 *
 * @property command the program to run, as an absolute path.
 * @property args the arguments passed to [command].
 * @property env extra environment variables, for example a wheel kept in another folder.
 */
data class ServerLaunch(
    val command: String,
    val args: List<String> = emptyList(),
    val env: Map<String, String> = emptyMap(),
)

/** The argument that makes the desktop app serve the wheel over MCP instead of opening a window (D-084). */
const val MCP_SERVER_FLAG = "--mcp"
