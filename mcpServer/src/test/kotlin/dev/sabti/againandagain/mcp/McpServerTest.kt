package dev.sabti.againandagain.mcp

import dev.sabti.againandagain.core.assistant.AssistantTools
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.DATABASE_FILE_NAME
import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.createSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.wheel.RevisionWheel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.io.asSink
import kotlinx.io.asSource
import kotlinx.io.buffered
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.PipedInputStream
import java.io.PipedOutputStream
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Talks to the server over a pair of pipes, exactly as an assistant app does over stdio. */
class McpServerTest {
    @OptIn(ExperimentalPathApi::class)
    @Test
    fun assistantCanSaveACardAndFindItAgainInOtherWords() {
        val folder = createTempDirectory("again-and-again-mcp")
        try {
            createSqlDriver(folder.resolve(DATABASE_FILE_NAME)).use { driver ->
                val database = WheelDatabase(driver)
                val wheel = RevisionWheel(
                    CardRepository(database, Dispatchers.IO),
                    SettingRepository(database, Dispatchers.IO),
                    Clock.System,
                )
                val server = createMcpServer(AssistantTools(wheel, utcOffset = { Duration.ZERO }))
                val toServer = PipedOutputStream()
                val fromServer = PipedInputStream()
                val serverInput = PipedInputStream(toServer)
                val serverOutput = PipedOutputStream(fromServer)
                val replies = fromServer.bufferedReader()

                runBlocking {
                    withTimeout(30.seconds) {
                        val serving = launch(Dispatchers.IO) {
                            server.serve(serverInput.asSource().buffered(), serverOutput.asSink().buffered())
                        }
                        val client = JsonRpcClient(toServer, replies)

                        val initialize = client.request(
                            "initialize",
                            buildJsonObject {
                                put("protocolVersion", "2025-06-18")
                                putJsonObject("capabilities") {}
                                putJsonObject("clientInfo") {
                                    put("name", "test")
                                    put("version", "1")
                                }
                            },
                        )
                        assertEquals(
                            "again-and-again",
                            initialize["serverInfo"]?.jsonObject?.get("name")?.jsonPrimitive?.content,
                        )
                        val instructions = initialize["instructions"]?.jsonPrimitive?.content.orEmpty()
                        assertTrue("call asked_before" in instructions, instructions)
                        client.notify("notifications/initialized")

                        val tools = client.request("tools/list").getValue("tools").jsonArray.map {
                            it.jsonObject.getValue("name").jsonPrimitive.content
                        }
                        assertEquals(
                            listOf("remember", "asked_before", "due_today", "record_answer", "suggest_chapter"),
                            tools,
                        )

                        val cardArguments = buildJsonObject {
                            put("topic", "Spring transactions")
                            put("question", "What does REQUIRES_NEW do when a transaction is already running?")
                            put("answer", "It suspends the outer transaction and starts a new one.")
                        }
                        val saved = client.callTool("remember", cardArguments)
                        assertTrue(saved.startsWith("Saved card "), saved)
                        repeat(2) {
                            val duplicate = client.callTool("remember", cardArguments)
                            assertTrue(duplicate.startsWith("Already saved as card "), duplicate)
                        }
                        val original = wheel.cards().single()

                        val found = client.callTool(
                            "asked_before",
                            buildJsonObject {
                                putJsonArray("keywords") {
                                    add("outer transaction")
                                    add("suspend")
                                }
                            },
                        )
                        assertTrue("Found 1 saved card" in found, found)

                        val reworded = client.callTool(
                            "remember",
                            buildJsonObject {
                                put("topic", "Spring transactions")
                                put("question", "How does REQUIRES_NEW affect an outer transaction?")
                                put("answer", "It suspends the outer transaction and runs another independently.")
                            },
                        )
                        assertTrue(reworded.startsWith("Nothing was saved"), reworded)
                        assertTrue(original.id in reworded, reworded)
                        assertEquals(listOf(original), wheel.cards())

                        val distinct = buildJsonObject {
                            put("topic", "Spring transactions")
                            put("question", "Which exceptions trigger rollback?")
                            put("answer", "Unchecked exceptions by default.")
                            putJsonArray("distinct_from") { add(original.id) }
                            put("distinction", "Rollback rules, not transaction propagation.")
                        }
                        assertTrue(client.callTool("remember", distinct).startsWith("Saved card "))
                        assertTrue(client.callTool("remember", distinct).startsWith("Already saved as card "))
                        assertEquals(2, wheel.cards().size)

                        val error = client.request(
                            "tools/call",
                            buildJsonObject {
                                put("name", "record_answer")
                                putJsonObject("arguments") {
                                    put("card_id", "missing")
                                    put("remembered", true)
                                }
                            },
                        )
                        assertTrue(error.getValue("isError").jsonPrimitive.boolean)

                        toServer.close()
                        serving.join()
                    }
                }
            }
        } finally {
            folder.deleteRecursively()
        }
    }

    private class JsonRpcClient(private val output: PipedOutputStream, private val input: java.io.BufferedReader) {
        private var lastId = 0

        fun notify(method: String) {
            write(
                buildJsonObject {
                    put("jsonrpc", "2.0")
                    put("method", method)
                },
            )
        }

        fun request(method: String, params: JsonObject = buildJsonObject {}): JsonObject {
            val id = ++lastId
            write(
                buildJsonObject {
                    put("jsonrpc", "2.0")
                    put("id", id)
                    put("method", method)
                    put("params", params)
                },
            )
            while (true) {
                val line = checkNotNull(input.readLine()) { "The server closed its output" }
                // Every line must be a JSON-RPC message: anything else on standard output breaks the assistant app.
                val message = Json.parseToJsonElement(line).jsonObject
                if (message["id"]?.jsonPrimitive?.int == id) return message.getValue("result").jsonObject
            }
        }

        fun callTool(name: String, arguments: JsonObject): String {
            val result = request(
                "tools/call",
                buildJsonObject {
                    put("name", name)
                    put("arguments", arguments)
                },
            )
            return result.getValue("content").jsonArray.single().jsonObject.getValue("text").jsonPrimitive.content
        }

        private fun write(message: JsonObject) {
            output.write((message.toString() + "\n").toByteArray())
            output.flush()
        }
    }
}
