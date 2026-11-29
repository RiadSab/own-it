package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.AppInfo
import java.nio.file.Path
import kotlin.io.path.Path

/** The environment variable that replaces the data folder, for tests and demos. */
const val DATA_FOLDER_VARIABLE = "AGAIN_AND_AGAIN_DATA_DIR"

/** The database file shared by the desktop app and every copy of the MCP server on this computer. */
fun defaultDatabaseFile(): Path = dataFolder(
    environment = System::getenv,
    osName = System.getProperty("os.name").orEmpty(),
    home = System.getProperty("user.home").orEmpty(),
).resolve(DATABASE_FILE_NAME)

/**
 * Returns the folder for the app's data on the desktop (D-029): [DATA_FOLDER_VARIABLE] when it is set,
 * otherwise the standard data folder of the OS.
 */
fun dataFolder(environment: (String) -> String?, osName: String, home: String): Path {
    environment(DATA_FOLDER_VARIABLE)?.takeIf { it.isNotBlank() }?.let { return Path(it) }

    val name = AppInfo.TECHNICAL_NAME
    val os = osName.lowercase()
    return when {
        os.startsWith("windows") -> environment("APPDATA")?.takeIf { it.isNotBlank() }
            ?.let { Path(it, name) }
            ?: Path(home, "AppData", "Roaming", name)

        os.startsWith("mac") -> Path(home, "Library", "Application Support", name)

        else -> environment("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }
            ?.let { Path(it, name) }
            ?: Path(home, ".local", "share", name)
    }
}
