package dev.sabti.againandagain.core.storage

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase

/** Opens the wheel database inside the app's sandbox, creating it on first use. */
fun createSqlDriver(): SqlDriver = NativeSqliteDriver(WheelDatabase.Schema, DATABASE_FILE_NAME)
