package dev.sabti.againandagain.mcp

import dev.sabti.againandagain.core.AppInfo
import dev.sabti.againandagain.core.assistant.AssistantTools
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.createSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.storage.defaultDatabaseFile
import dev.sabti.againandagain.core.wheel.RevisionWheel
import dev.sabti.againandagain.core.wheel.systemUtcOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.io.asSink
import kotlinx.io.asSource
import kotlinx.io.buffered
import kotlin.time.Clock

/**
 * Entry point of the MCP server that assistant apps start over stdio.
 *
 * Standard output carries MCP messages only. Everything else, including what libraries print, goes to standard error.
 */
fun main() {
    // Keep the real standard output for MCP, and send any other output, such as a library's println, to standard error.
    val mcpOutput = System.out
    System.setOut(System.err)
    System.setProperty("kotlin-logging.logStartupMessage", "false")
    System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "warn")

    val databaseFile = defaultDatabaseFile()
    System.err.println("${AppInfo.TECHNICAL_NAME} MCP server ${AppInfo.VERSION}, wheel at $databaseFile")

    createSqlDriver(databaseFile).use { driver ->
        val database = WheelDatabase(driver)
        val wheel = RevisionWheel(
            CardRepository(database, Dispatchers.IO),
            SettingRepository(database, Dispatchers.IO),
            Clock.System,
        )
        val server = createMcpServer(AssistantTools(wheel, utcOffset = ::systemUtcOffset))
        runBlocking {
            server.serve(input = System.`in`.asSource().buffered(), output = mcpOutput.asSink().buffered())
        }
    }
}
