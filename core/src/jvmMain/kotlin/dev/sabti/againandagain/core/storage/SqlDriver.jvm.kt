package dev.sabti.againandagain.core.storage

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

/** Opens the database file at [databaseFile] for the desktop app or the MCP server, creating it on first use. */
fun createSqlDriver(databaseFile: Path): SqlDriver {
    val file = databaseFile.toAbsolutePath()
    file.parent?.let(Files::createDirectories)
    return JdbcSqliteDriver("jdbc:sqlite:$file", Properties(), WheelDatabase.Schema)
}
