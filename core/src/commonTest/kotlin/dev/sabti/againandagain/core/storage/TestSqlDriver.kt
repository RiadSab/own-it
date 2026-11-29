package dev.sabti.againandagain.core.storage

import app.cash.sqldelight.db.SqlDriver

/** Opens an empty in-memory database with the wheel's tables. */
expect fun createTestSqlDriver(): SqlDriver
