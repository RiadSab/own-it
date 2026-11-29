package dev.sabti.againandagain.core.storage

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase

/** Opens the app's database, creating it on first use. */
fun createSqlDriver(context: Context, databaseName: String = DATABASE_FILE_NAME): SqlDriver =
    AndroidSqliteDriver(WheelDatabase.Schema, context, databaseName)
