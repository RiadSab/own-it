package dev.sabti.againandagain.core.assistant.connect

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AssistantConfigTest {
    private val launch = ServerLaunch(
        command = "C:\\Program Files\\Java\\bin\\java.exe",
        args = listOf("-cp", "a.jar;b \"quoted\".jar", "dev.sabti.Main", MCP_SERVER_FLAG),
        env = mapOf("AGAIN_AND_AGAIN_DATA_DIR" to "/home/me/demo wheel"),
    )

    @Test
    fun theStatusComparesTheConfiguredCommandWithThisApp() {
        val older = launch.copy(args = listOf("old"))

        assertEquals(ConnectionStatus.CONNECTED, connectionStatus(isAppFound = true, current = launch, wanted = launch))
        assertEquals(ConnectionStatus.OUTDATED, connectionStatus(isAppFound = true, current = older, wanted = launch))
        assertEquals(
            ConnectionStatus.NOT_CONNECTED,
            connectionStatus(isAppFound = true, current = null, wanted = launch),
        )
        assertEquals(
            ConnectionStatus.APP_NOT_FOUND,
            connectionStatus(isAppFound = false, current = null, wanted = launch),
        )
        // An entry is shown even when the app itself was not found.
        assertEquals(
            ConnectionStatus.CONNECTED,
            connectionStatus(isAppFound = false, current = launch, wanted = launch),
        )
    }

    @Test
    fun theJsonEntryIsAddedWithoutTouchingOtherSettingsAndReadBack() {
        val before = """{"theme":"dark","mcpServers":{"files":{"command":"npx","args":["-y","files"]}}}"""

        val after = assertIs<ConfigEdit.Changed>(jsonWithServer(before, launch)).text

        val root = Json.parseToJsonElement(after).jsonObject
        assertEquals(JsonPrimitive("dark"), root["theme"])
        assertEquals(setOf("files", "again-and-again"), root["mcpServers"]?.jsonObject?.keys)
        assertEquals(launch, jsonServerLaunch(after))
        assertEquals(ServerLaunch("npx", listOf("-y", "files")), jsonServerLaunch(after, name = "files"))
    }

    @Test
    fun aMissingOrEmptyJsonFileGetsTheEntryAndAnOlderEntryIsReplaced() {
        val fresh = assertIs<ConfigEdit.Changed>(jsonWithServer(null, launch)).text
        val older = assertIs<ConfigEdit.Changed>(jsonWithServer(" ", launch.copy(command = "old"))).text

        val replaced = assertIs<ConfigEdit.Changed>(jsonWithServer(older, launch)).text

        assertEquals(launch, jsonServerLaunch(fresh))
        assertEquals(launch, jsonServerLaunch(replaced))
        assertEquals(1, Json.parseToJsonElement(replaced).jsonObject["mcpServers"]?.jsonObject?.size)
    }

    @Test
    fun extraFieldsSuchAsAlwaysLoadDoNotChangeTheLaunch() {
        val text = assertIs<ConfigEdit.Changed>(
            jsonWithServer(
                null,
                launch,
                extra = mapOf(
                    "type" to JsonPrimitive("stdio"),
                    "alwaysLoad" to JsonPrimitive(true),
                ),
            ),
        ).text

        assertTrue("\"alwaysLoad\": true" in text)
        assertEquals(launch, jsonServerLaunch(text))
    }

    @Test
    fun disconnectingRemovesOnlyTheWheelFromJson() {
        val connected = assertIs<ConfigEdit.Changed>(
            jsonWithServer("""{"mcpServers":{"files":{"command":"npx"}}}""", launch),
        ).text

        val after = assertIs<ConfigEdit.Changed>(jsonWithoutServer(connected)).text

        assertNull(jsonServerLaunch(after))
        assertEquals(ServerLaunch("npx"), jsonServerLaunch(after, name = "files"))
        assertEquals("{}", assertIs<ConfigEdit.Changed>(jsonWithoutServer("{}")).text)
    }

    @Test
    fun brokenJsonIsNeverRewritten() {
        assertEquals(ConfigEdit.Unreadable, jsonWithServer("{ not json", launch))
        assertEquals(ConfigEdit.Unreadable, jsonWithServer("[1, 2]", launch))
        assertEquals(ConfigEdit.Unreadable, jsonWithServer("""{"mcpServers": []}""", launch))
        assertEquals(ConfigEdit.Unreadable, jsonWithoutServer("{ not json"))
        assertNull(jsonServerLaunch("""{"mcpServers":{"again-and-again":{"command":3}}}"""))
    }

    @Test
    fun theManualSetupIsACompleteMcpServersBlock() {
        assertEquals(launch, jsonServerLaunch(manualSetupJson(launch)))
    }

    @Test
    fun theTomlTablesAreAppendedAfterOtherSettingsAndReadBack() {
        val before = "model = \"gpt\"\n\n[mcp_servers.context7]\n" +
            "command = \"npx\"\nargs = [\"-y\", \"@upstash/context7-mcp\"]\n"

        val after = assertIs<ConfigEdit.Changed>(tomlWithServer(before, launch)).text

        assertTrue(after.startsWith(before))
        assertTrue("[mcp_servers.again-and-again]\n" in after)
        assertTrue("[mcp_servers.again-and-again.env]\n" in after)
        assertEquals(launch, tomlServerLaunch(after))
        assertEquals(
            ServerLaunch("npx", listOf("-y", "@upstash/context7-mcp")),
            tomlServerLaunch(after, name = "context7"),
        )
    }

    @Test
    fun anOlderTomlEntryIsReplacedInPlaceOfItsTables() {
        val older = assertIs<ConfigEdit.Changed>(tomlWithServer("model = \"gpt\"\n", launch.copy(command = "old"))).text
        val withMore = "$older\n[profiles.work]\nmodel = \"other\"\n"

        val after = assertIs<ConfigEdit.Changed>(tomlWithServer(withMore, launch)).text

        assertEquals(launch, tomlServerLaunch(after))
        assertEquals(1, Regex("""\[mcp_servers\.again-and-again]""").findAll(after).count())
        assertTrue("[profiles.work]\nmodel = \"other\"\n" in after)
        assertTrue(after.startsWith("model = \"gpt\"\n"))
    }

    @Test
    fun quotedTomlHeadersAndLiteralStringsAreRead() {
        val text = "[mcp_servers.\"again-and-again\"]\ncommand = 'C:\\java.exe'\nargs = [ \"--mcp\" ] # flag\n"

        assertEquals(ServerLaunch("C:\\java.exe", listOf("--mcp")), tomlServerLaunch(text))
        assertNull(tomlServerLaunch(assertIs<ConfigEdit.Changed>(tomlWithoutServer(text)).text))
    }

    @Test
    fun disconnectingRemovesOnlyTheWheelTablesFromToml() {
        val before = "model = \"gpt\"\n"
        val connected = assertIs<ConfigEdit.Changed>(tomlWithServer(before, launch)).text

        assertEquals(before, assertIs<ConfigEdit.Changed>(tomlWithoutServer(connected)).text)
        assertEquals(before, assertIs<ConfigEdit.Changed>(tomlWithoutServer(before)).text)
        assertEquals("", assertIs<ConfigEdit.Changed>(tomlWithoutServer(tomlWithServerText(null))).text)
    }

    @Test
    fun aWheelConfiguredInAnotherTomlFormIsNeverDuplicated() {
        val inline = "mcp_servers.again-and-again.command = \"java\"\n"

        assertEquals(ConfigEdit.Unreadable, tomlWithServer(inline, launch))
        assertEquals(ConfigEdit.Unreadable, tomlWithoutServer(inline))
    }

    @Test
    fun tomlStringsEscapeQuotesBackslashesAndControlCharacters() {
        assertEquals("\"a\\\"b\\\\c\\nd\\u0001\"", tomlString("a\"b\\c\nd\u0001"))
    }

    private fun tomlWithServerText(text: String?) = assertIs<ConfigEdit.Changed>(tomlWithServer(text, launch)).text
}
