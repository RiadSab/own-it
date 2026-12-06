package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.AppInfo
import java.nio.file.Path
import kotlin.io.path.Path

/** The environment variable that replaces the data folder, for tests and demos (D-095). */
const val DATA_FOLDER_VARIABLE = "OWN_IT_DATA_DIR"

/**
 * The database file shared by the desktop app and every copy of the MCP server on this computer. A wheel saved under
 * the legacy name is copied to it the first time (D-095).
 */
fun defaultDatabaseFile(): Path = desktopDatabaseFile(
    environment = System::getenv,
    osName = System.getProperty("os.name").orEmpty(),
    home = System.getProperty("user.home").orEmpty(),
)

/**
 * Returns the desktop's database file in [dataFolder], after carrying over a wheel saved under the legacy name
 * (D-095): `again-and-again.db` in the same folder, or, without [DATA_FOLDER_VARIABLE], in the legacy data folder.
 */
fun desktopDatabaseFile(environment: (String) -> String?, osName: String, home: String): Path {
    val folder = dataFolder(environment, osName, home)
    val isCustomFolder = !environment(DATA_FOLDER_VARIABLE).isNullOrBlank()
    val legacyFolders = if (isCustomFolder) {
        listOf(folder)
    } else {
        listOf(folder, dataFolder(environment, osName, home, name = AppInfo.LEGACY_TECHNICAL_NAME))
    }
    return carriedOverDatabase(
        databaseFile = folder.resolve(DATABASE_FILE_NAME),
        legacyFiles = legacyFolders.map { it.resolve(LEGACY_DATABASE_FILE_NAME) },
    )
}

/**
 * Returns the folder for the app's data on the desktop (D-029): [DATA_FOLDER_VARIABLE] when it is set,
 * otherwise the standard data folder of the OS.
 */
fun dataFolder(
    environment: (String) -> String?,
    osName: String,
    home: String,
    name: String = AppInfo.TECHNICAL_NAME,
): Path {
    if (name ==
        AppInfo.TECHNICAL_NAME
    ) {
        environment(DATA_FOLDER_VARIABLE)?.takeIf { it.isNotBlank() }?.let { return Path(it) }
    }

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
