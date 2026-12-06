package dev.sabti.againandagain.core.storage

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import co.touchlab.sqliter.DatabaseFileContext
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager

/** Opens the wheel database inside the app's sandbox, creating it on first use. */
fun createSqlDriver(): SqlDriver {
    moveLegacyDatabase()
    return NativeSqliteDriver(WheelDatabase.Schema, DATABASE_FILE_NAME)
}

// Renames a wheel saved under the legacy name and its journal files before the database opens (D-095). The paths
// come from SQLiter, which the native driver uses to place the file.
@OptIn(ExperimentalForeignApi::class)
private fun moveLegacyDatabase() {
    val files = NSFileManager.defaultManager
    val legacy = DatabaseFileContext.databasePath(LEGACY_DATABASE_FILE_NAME, null)
    val target = DatabaseFileContext.databasePath(DATABASE_FILE_NAME, null)
    if (files.fileExistsAtPath(target) || !files.fileExistsAtPath(legacy)) return
    if (!files.moveItemAtPath(legacy, toPath = target, error = null)) return
    listOf("-wal", "-shm", "-journal").forEach { suffix ->
        if (files.fileExistsAtPath(
                legacy + suffix,
            )
        ) {
            files.moveItemAtPath(legacy + suffix, toPath = target + suffix, error = null)
        }
    }
}
