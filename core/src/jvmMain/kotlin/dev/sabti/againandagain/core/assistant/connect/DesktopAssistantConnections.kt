package dev.sabti.againandagain.core.assistant.connect

import dev.sabti.againandagain.core.AppInfo
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.isExecutable
import kotlin.io.path.isRegularFile
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeText

/**
 * Connects the assistant apps of this computer by editing their configuration where they keep it (D-084):
 * Claude Desktop's `claude_desktop_config.json`, Codex's `config.toml`, and Claude Code through its own `claude mcp`
 * command. Before a file changes, its previous version is kept next to it with the `.own-it.bak` suffix.
 *
 * @param launch how assistant apps start the wheel from this app.
 * @param environment reads environment variables, such as `APPDATA`, `CODEX_HOME` and `PATH`.
 * @param dispatcher where the blocking file and process calls run, usually `Dispatchers.IO`.
 */
class DesktopAssistantConnections(
    private val launch: ServerLaunch,
    private val home: Path,
    osName: String,
    private val environment: (String) -> String?,
    private val dispatcher: CoroutineDispatcher,
    private val runCommand: CommandRunner = ProcessCommandRunner,
) : AssistantConnections {
    private val os = osName.lowercase()
    private val isWindows = os.startsWith("windows")

    /** Claude Desktop's configuration file, where its MCP documentation puts it on each OS. */
    val claudeDesktopConfig: Path = when {
        os.startsWith("mac") -> home.resolve("Library/Application Support/Claude")

        isWindows -> (
            environment("APPDATA")?.takeIf { it.isNotBlank() }?.let { Path(it) }
                ?: home.resolve("AppData/Roaming")
            ).resolve("Claude")

        else -> home.resolve(".config/Claude")
    }.resolve("claude_desktop_config.json")

    /** Claude Code's user configuration, which holds its user-scope MCP servers. */
    val claudeCodeConfig: Path = home.resolve(".claude.json")

    /** Codex's configuration, in `CODEX_HOME` or `~/.codex`. */
    val codexConfig: Path = (
        environment("CODEX_HOME")?.takeIf { it.isNotBlank() }?.let { Path(it) }
            ?: home.resolve(".codex")
        ).resolve("config.toml")

    override val manualSetup: String = manualSetupJson(launch)

    override suspend fun connections(): List<AssistantConnection> = withContext(dispatcher) {
        val claude = findClaude()
        listOf(
            AssistantConnection(
                AssistantApp.CLAUDE_DESKTOP,
                jsonStatus(claudeDesktopConfig.parent.isDirectory(), read(claudeDesktopConfig)),
            ),
            AssistantConnection(
                AssistantApp.CLAUDE_CODE,
                jsonStatus(claude != null, read(claudeCodeConfig)),
                canConnect = claude != null,
            ),
            AssistantConnection(
                AssistantApp.CODEX,
                read(codexConfig).let { text ->
                    connectionStatus(
                        codexConfig.parent.isDirectory(),
                        tomlServerLaunch(text),
                        launch,
                        hasLegacyEntry = tomlServerLaunch(text, AppInfo.LEGACY_TECHNICAL_NAME) != null,
                    )
                },
            ),
        )
    }

    override suspend fun connect(app: AssistantApp): ConnectResult = withContext(dispatcher) {
        when (app) {
            AssistantApp.CLAUDE_DESKTOP -> edit(claudeDesktopConfig) { text ->
                withoutLegacyEntry(text, ::jsonWithoutServer) { jsonWithServer(it, launch) }
            }

            AssistantApp.CODEX -> edit(codexConfig) { text ->
                withoutLegacyEntry(text, ::tomlWithoutServer) { tomlWithServer(it, launch) }
            }

            AssistantApp.CLAUDE_CODE -> connectClaudeCode()
        }
    }

    override suspend fun disconnect(app: AssistantApp): ConnectResult = withContext(dispatcher) {
        when (app) {
            AssistantApp.CLAUDE_DESKTOP -> edit(claudeDesktopConfig) { text ->
                withoutLegacyEntry(text, ::jsonWithoutServer) { jsonWithoutServer(it) }
            }

            AssistantApp.CODEX -> edit(codexConfig) { text ->
                withoutLegacyEntry(text, ::tomlWithoutServer) { tomlWithoutServer(it) }
            }

            AssistantApp.CLAUDE_CODE -> {
                val claude = findClaude() ?: return@withContext ConnectResult.Failed(ConnectProblem.COMMAND_FAILED)
                removeLegacyClaudeCodeEntry(claude)
                val text = read(claudeCodeConfig)
                if (jsonServerLaunch(text) == null || runCommand.run(removeCommand(claude), input = null) == 0) {
                    ConnectResult.Done
                } else {
                    ConnectResult.Failed(ConnectProblem.COMMAND_FAILED)
                }
            }
        }
    }

    // `claude mcp add-json` at user scope, with `alwaysLoad` so new sessions wait for the wheel (D-083). The JSON goes
    // through standard input, which avoids quoting it on Windows; older versions take it as an argument instead.
    private fun connectClaudeCode(): ConnectResult {
        val claude = findClaude() ?: return ConnectResult.Failed(ConnectProblem.COMMAND_FAILED)
        removeLegacyClaudeCodeEntry(claude)
        if (jsonServerLaunch(read(claudeCodeConfig)) != null) runCommand.run(removeCommand(claude), input = null)
        val entry = jsonServerEntry(
            launch,
            extra = mapOf("type" to JsonPrimitive("stdio"), "alwaysLoad" to JsonPrimitive(true)),
        ).toString()
        val add = listOf(claude, "mcp", "add-json", "--scope", "user", AppInfo.TECHNICAL_NAME)
        val added = runCommand.run(add + "-", input = entry) == 0 ||
            (!isWindows && runCommand.run(add + entry, input = null) == 0)
        return if (added) ConnectResult.Done else ConnectResult.Failed(ConnectProblem.COMMAND_FAILED)
    }

    private fun removeCommand(claude: String, name: String = AppInfo.TECHNICAL_NAME) =
        listOf(claude, "mcp", "remove", name, "-s", "user")

    // An entry from a version before D-095 would give Claude Code the wheel's tools twice.
    private fun removeLegacyClaudeCodeEntry(claude: String) {
        if (jsonServerLaunch(read(claudeCodeConfig), AppInfo.LEGACY_TECHNICAL_NAME) != null) {
            runCommand.run(removeCommand(claude, AppInfo.LEGACY_TECHNICAL_NAME), input = null)
        }
    }

    private fun jsonStatus(isAppFound: Boolean, text: String?): ConnectionStatus = connectionStatus(
        isAppFound,
        jsonServerLaunch(text),
        launch,
        hasLegacyEntry = jsonServerLaunch(text, AppInfo.LEGACY_TECHNICAL_NAME) != null,
    )

    // Looks for `claude` on the PATH. On Windows only the native `claude.exe` is used, since an npm `claude.cmd`
    // would need its JSON argument quoted for cmd.exe.
    private fun findClaude(): String? {
        val name = if (isWindows) "claude.exe" else "claude"
        return environment("PATH").orEmpty()
            .split(java.io.File.pathSeparatorChar)
            .filter { it.isNotBlank() }
            .map { Path(it).resolve(name) }
            .firstOrNull { it.isRegularFile() && it.isExecutable() }
            ?.toString()
    }

    private fun read(file: Path): String? = try {
        if (file.exists()) file.readText() else null
    } catch (_: IOException) {
        null
    }

    private fun edit(file: Path, change: (String?) -> ConfigEdit): ConnectResult {
        val before = read(file)
        if (before == null && file.exists()) return ConnectResult.Failed(ConnectProblem.UNREADABLE_CONFIG)
        val after = when (val edit = change(before)) {
            ConfigEdit.Unreadable -> return ConnectResult.Failed(ConnectProblem.UNREADABLE_CONFIG)
            is ConfigEdit.Changed -> edit.text
        }
        if (after == before.orEmpty()) return ConnectResult.Done
        return try {
            file.parent.createDirectories()
            if (before != null) file.resolveSibling("${file.name}.own-it.bak").writeText(before)
            // Writing next to the file and moving it in place never leaves a half-written configuration.
            val temporary = Files.createTempFile(file.parent, file.name, ".tmp")
            temporary.writeText(after)
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            ConnectResult.Done
        } catch (_: IOException) {
            ConnectResult.Failed(ConnectProblem.WRITE_FAILED)
        }
    }
}
