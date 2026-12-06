package dev.sabti.againandagain.core.storage

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.sql.DriverManager
import java.sql.SQLException
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.name

/**
 * Returns [databaseFile], after copying the first of [legacyFiles] that exists into it when it does not exist yet
 * (D-095). The copy is a consistent snapshot made by SQLite's `VACUUM INTO`, so an older MCP server that still has
 * the legacy file open is not disturbed, and the legacy file stays as it was, as a backup. If the copy fails, the
 * legacy file is returned and used as before, and the copy is tried again at the next start.
 */
fun carriedOverDatabase(databaseFile: Path, legacyFiles: List<Path>): Path {
    if (databaseFile.exists()) return databaseFile
    val legacy = legacyFiles.firstOrNull { it.isRegularFile() } ?: return databaseFile
    val folder = databaseFile.toAbsolutePath().parent
    return try {
        Files.createDirectories(folder)
        val copy = folder.resolve("${databaseFile.name}.copy-${ProcessHandle.current().pid()}")
        copy.deleteIfExists()
        DriverManager.getConnection("jdbc:sqlite:${legacy.toAbsolutePath()}").use { connection ->
            connection.createStatement().use { it.execute("VACUUM INTO '${copy.toString().replace("'", "''")}'") }
        }
        // Another process that started at the same moment may have finished first; its copy is the same wheel.
        if (databaseFile.exists()) {
            copy.deleteIfExists()
        } else {
            Files.move(copy, databaseFile, StandardCopyOption.ATOMIC_MOVE)
        }
        System.err.println("Carried the wheel over from $legacy to $databaseFile")
        databaseFile
    } catch (failure: SQLException) {
        System.err.println("Could not carry the wheel over from $legacy, so it is used where it is: ${failure.message}")
        legacy
    } catch (failure: java.io.IOException) {
        System.err.println("Could not carry the wheel over from $legacy, so it is used where it is: ${failure.message}")
        legacy
    }
}
