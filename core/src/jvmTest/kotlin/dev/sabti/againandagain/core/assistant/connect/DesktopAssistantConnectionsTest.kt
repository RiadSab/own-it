package dev.sabti.againandagain.core.assistant.connect

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.setPosixFilePermissions
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopAssistantConnectionsTest {
    private val home: Path = Files.createTempDirectory("assistant-home")
    private val bin: Path = home.resolve("bin").createDirectories()
    private val launch = ServerLaunch("/opt/java/bin/java", listOf("-cp", "app.jar", "Main", MCP_SERVER_FLAG))
    private val commands = mutableListOf<Pair<List<String>, String?>>()
    private var exitCode = 0

    @AfterTest
    fun deleteHome() {
        home.toFile().deleteRecursively()
    }

    @Test
    fun appsThatAreNotInstalledAreReportedAsNotFound() = runTest {
        val connections = connections(StandardTestDispatcher(testScheduler))

        assertEquals(
            listOf(ConnectionStatus.APP_NOT_FOUND, ConnectionStatus.APP_NOT_FOUND, ConnectionStatus.APP_NOT_FOUND),
            connections.connections().map { it.status },
        )
        assertEquals(false, connections.connections().single { it.app == AssistantApp.CLAUDE_CODE }.canConnect)
    }

    @Test
    fun claudeDesktopIsConnectedInItsLinuxConfigFolderWithABackup() = runTest {
        val connections = connections(StandardTestDispatcher(testScheduler))
        val config = home.resolve(".config/Claude/claude_desktop_config.json")
        config.parent.createDirectories()
        config.writeText("""{"mcpServers":{"files":{"command":"npx"}}}""")

        assertEquals(ConnectResult.Done, connections.connect(AssistantApp.CLAUDE_DESKTOP))

        assertEquals(config, connections.claudeDesktopConfig)
        assertEquals(launch, jsonServerLaunch(config.readText()))
        assertEquals(
            """{"mcpServers":{"files":{"command":"npx"}}}""",
            config.resolveSibling("claude_desktop_config.json.own-it.bak").readText(),
        )
        assertEquals(ConnectionStatus.CONNECTED, connections.status(AssistantApp.CLAUDE_DESKTOP))

        assertEquals(ConnectResult.Done, connections.disconnect(AssistantApp.CLAUDE_DESKTOP))
        assertEquals(ConnectionStatus.NOT_CONNECTED, connections.status(AssistantApp.CLAUDE_DESKTOP))
    }

    @Test
    fun claudeDesktopUsesAppDataOnWindowsAndApplicationSupportOnMac() {
        val windows = DesktopAssistantConnections(
            launch,
            home,
            osName = "Windows 11",
            environment = { if (it == "APPDATA") "C:\\Users\\me\\AppData\\Roaming" else null },
            dispatcher = StandardTestDispatcher(),
        )
        val mac = DesktopAssistantConnections(launch, home, "Mac OS X", { null }, StandardTestDispatcher())

        assertTrue(
            windows.claudeDesktopConfig.toString().endsWith(
                "Claude${java.io.File.separator}claude_desktop_config.json",
            ),
        )
        assertTrue(windows.claudeDesktopConfig.toString().startsWith("C:\\Users\\me\\AppData\\Roaming"))
        assertEquals(
            home.resolve("Library/Application Support/Claude/claude_desktop_config.json"),
            mac.claudeDesktopConfig,
        )
    }

    @Test
    fun codexIsConnectedInCodexHomeAndAnUnreadableFileIsLeftAlone() = runTest {
        val codexHome = home.resolve("codex-home").createDirectories()
        val connections =
            connections(StandardTestDispatcher(testScheduler), mapOf("CODEX_HOME" to codexHome.toString()))
        val config = codexHome.resolve("config.toml")
        config.writeText("model = \"gpt\"\n")

        assertEquals(ConnectResult.Done, connections.connect(AssistantApp.CODEX))
        assertEquals(launch, tomlServerLaunch(config.readText()))
        assertEquals(ConnectionStatus.CONNECTED, connections.status(AssistantApp.CODEX))

        val inline = "mcp_servers.own-it.command = \"java\"\n"
        config.writeText(inline)
        assertEquals(ConnectResult.Failed(ConnectProblem.UNREADABLE_CONFIG), connections.connect(AssistantApp.CODEX))
        assertEquals(inline, config.readText())
    }

    @Test
    fun claudeCodeIsConnectedThroughItsCommandWithAlwaysLoad() = runTest {
        installClaude()
        val connections = connections(StandardTestDispatcher(testScheduler))

        assertEquals(ConnectionStatus.NOT_CONNECTED, connections.status(AssistantApp.CLAUDE_CODE))
        assertEquals(ConnectResult.Done, connections.connect(AssistantApp.CLAUDE_CODE))

        val (command, input) = commands.single()
        assertEquals(
            listOf(bin.resolve("claude").toString(), "mcp", "add-json", "--scope", "user", "own-it", "-"),
            command,
        )
        assertEquals(launch, jsonServerLaunch("""{"mcpServers":{"own-it":$input}}"""))
        assertTrue("\"alwaysLoad\":true" in input.orEmpty())
    }

    @Test
    fun anExistingClaudeCodeEntryIsRemovedFirstAndOlderVersionsGetTheJsonAsAnArgument() = runTest {
        installClaude()
        home.resolve(".claude.json").writeText("""{"mcpServers":{"own-it":{"command":"old"}}}""")
        val connections = connections(StandardTestDispatcher(testScheduler))
        assertEquals(ConnectionStatus.OUTDATED, connections.status(AssistantApp.CLAUDE_CODE))
        exitCode = 1

        assertEquals(ConnectResult.Failed(ConnectProblem.COMMAND_FAILED), connections.connect(AssistantApp.CLAUDE_CODE))

        assertEquals(listOf("mcp", "remove", "own-it", "-s", "user"), commands[0].first.drop(1))
        assertEquals("-", commands[1].first.last())
        assertTrue(commands[2].first.last().startsWith("{"))
    }

    @Test
    fun entriesUnderTheLegacyNameNeedUpdateAndAreReplacedOnConnect() = runTest {
        installClaude()
        val desktop = home.resolve(".config/Claude/claude_desktop_config.json")
        desktop.parent.createDirectories()
        desktop.writeText("""{"mcpServers":{"files":{"command":"npx"},"again-and-again":{"command":"old"}}}""")
        val codex = home.resolve(".codex/config.toml")
        codex.parent.createDirectories()
        codex.writeText("model = \"gpt\"\n\n[mcp_servers.again-and-again]\ncommand = \"old\"\nargs = []\n")
        home.resolve(".claude.json").writeText("""{"mcpServers":{"again-and-again":{"command":"old"}}}""")
        val connections = connections(StandardTestDispatcher(testScheduler))

        assertEquals(
            listOf(ConnectionStatus.OUTDATED, ConnectionStatus.OUTDATED, ConnectionStatus.OUTDATED),
            connections.connections().map { it.status },
        )

        assertEquals(ConnectResult.Done, connections.connect(AssistantApp.CLAUDE_DESKTOP))
        assertEquals(ConnectResult.Done, connections.connect(AssistantApp.CODEX))
        assertEquals(ConnectResult.Done, connections.connect(AssistantApp.CLAUDE_CODE))

        assertEquals(launch, jsonServerLaunch(desktop.readText()))
        assertEquals(null, jsonServerLaunch(desktop.readText(), "again-and-again"))
        assertTrue("\"files\"" in desktop.readText())
        assertEquals(launch, tomlServerLaunch(codex.readText()))
        assertTrue("again-and-again" !in codex.readText())
        assertTrue(codex.readText().startsWith("model = \"gpt\""))
        assertEquals(listOf("mcp", "remove", "again-and-again", "-s", "user"), commands[0].first.drop(1))
        assertEquals("own-it", commands[1].first.dropLast(1).last())
        assertEquals(ConnectionStatus.CONNECTED, connections.status(AssistantApp.CLAUDE_DESKTOP))
        assertEquals(ConnectionStatus.CONNECTED, connections.status(AssistantApp.CODEX))
    }

    private fun installClaude() {
        bin.resolve("claude").apply {
            writeText("#!/bin/sh\n")
            setPosixFilePermissions(java.nio.file.attribute.PosixFilePermissions.fromString("rwxr-xr-x"))
        }
        check(bin.resolve("claude").exists())
    }

    private fun connections(
        dispatcher: kotlinx.coroutines.CoroutineDispatcher,
        variables: Map<String, String> = emptyMap(),
    ) = DesktopAssistantConnections(
        launch = launch,
        home = home,
        osName = "Linux",
        environment = { name -> if (name == "PATH") bin.toString() else variables[name] },
        dispatcher = dispatcher,
        runCommand = { command, input ->
            commands += command to input
            exitCode
        },
    )

    private suspend fun DesktopAssistantConnections.status(app: AssistantApp) =
        connections().single { it.app == app }.status
}
