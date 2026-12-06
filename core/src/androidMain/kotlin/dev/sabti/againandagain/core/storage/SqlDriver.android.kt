package dev.sabti.againandagain.core.storage

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase

/** Opens the app's database, creating it on first use. A wheel saved under the legacy name is moved first (D-095). */
fun createSqlDriver(context: Context, databaseName: String = DATABASE_FILE_NAME): SqlDriver {
    if (databaseName == DATABASE_FILE_NAME) {
        moveLegacyDatabaseFiles(
            legacy = context.getDatabasePath(LEGACY_DATABASE_FILE_NAME),
            target = context.getDatabasePath(DATABASE_FILE_NAME),
        )
    }
    return AndroidSqliteDriver(WheelDatabase.Schema, context, databaseName)
}
