package dev.sabti.againandagain.core.storage

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import java.util.Properties

actual fun createTestSqlDriver(): SqlDriver =
    JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties(), WheelDatabase.Schema)
