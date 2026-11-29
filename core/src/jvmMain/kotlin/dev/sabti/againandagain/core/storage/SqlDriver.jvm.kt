package dev.sabti.againandagain.core.storage

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

/** How long a write waits for another process to finish its own write before it fails. */
const val BUSY_TIMEOUT_MILLIS = 5_000

/**
 * Opens the database file at [databaseFile] for the desktop app or the MCP server, creating it on first use.
 *
 * Several processes may open the same file (D-030): WAL mode lets them read while one writes, and the busy timeout
 * makes a writer wait for another. [CardRepository.update] takes the write lock before it reads, so a
 * read-change-save cannot lose another process's change.
 */
fun createSqlDriver(databaseFile: Path = defaultDatabaseFile()): SqlDriver {
    val file = databaseFile.toAbsolutePath()
    file.parent?.let(Files::createDirectories)
    val properties = Properties().apply {
        setProperty("journal_mode", "WAL")
        setProperty("busy_timeout", BUSY_TIMEOUT_MILLIS.toString())
    }
    return JdbcSqliteDriver("jdbc:sqlite:$file", properties, WheelDatabase.Schema)
}
