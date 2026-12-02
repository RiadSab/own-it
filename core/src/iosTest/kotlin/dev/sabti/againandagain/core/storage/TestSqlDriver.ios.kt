package dev.sabti.againandagain.core.storage

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.inMemoryDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase

/** Opens an empty in-memory database using the same SQLite driver as the iOS app. */
actual fun createTestSqlDriver(): SqlDriver = inMemoryDriver(WheelDatabase.Schema)
