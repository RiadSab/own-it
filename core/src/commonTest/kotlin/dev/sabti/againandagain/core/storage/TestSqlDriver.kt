package dev.sabti.againandagain.core.storage

import app.cash.sqldelight.db.SqlDriver

/** Opens an empty in-memory database with the wheel's tables. */
expect fun createTestSqlDriver(): SqlDriver

/** Closes the SQLDelight driver on every target, even if a test fails. */
internal inline fun <T> withTestSqlDriver(block: (SqlDriver) -> T): T {
    val driver = createTestSqlDriver()
    return AutoCloseable(driver::close).use { block(driver) }
}
