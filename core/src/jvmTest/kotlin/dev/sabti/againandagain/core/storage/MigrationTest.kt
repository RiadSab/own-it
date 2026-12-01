package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.storage.db.WheelDatabase
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import java.sql.DriverManager
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours

class MigrationTest {
    @OptIn(ExperimentalPathApi::class)
    @Test
    fun databaseFromVersionOneGainsTheSettingTableAndKeepsItsCards() = runTest {
        val folder = createTempDirectory("again-and-again-migration")
        try {
            val file = folder.resolve(DATABASE_FILE_NAME)
            // A database file as version 1 of the schema created it, with one card.
            DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
                connection.createStatement().use { statement ->
                    VERSION_ONE_SCHEMA.forEach(statement::execute)
                    statement.execute(
                        "INSERT INTO card VALUES ('card-1', 'SQL', 'What is a covering index?', " +
                            "'An index with every column.', NULL, 0, 86400000, 86400000, 0, NULL)",
                    )
                    statement.execute("PRAGMA user_version = 1")
                }
            }

            createSqlDriver(file).use { driver ->
                val database = WheelDatabase(driver)
                val dispatcher = StandardTestDispatcher(testScheduler)
                val settings = SettingRepository(database, dispatcher)

                settings.saveJoinDelay(3.hours)

                assertEquals(3.hours, settings.joinDelay())
                assertEquals(listOf("card-1"), CardRepository(database, dispatcher).all().map { it.id })
                assertEquals(WheelDatabase.Schema.version, userVersion(file))
            }
        } finally {
            folder.deleteRecursively()
        }
    }

    private fun userVersion(file: java.nio.file.Path): Long =
        DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("PRAGMA user_version").use { result -> result.getLong(1) }
            }
        }

    private companion object {
        val VERSION_ONE_SCHEMA = listOf(
            """
            CREATE TABLE card (
                id TEXT NOT NULL PRIMARY KEY, topic TEXT NOT NULL, question TEXT NOT NULL, answer TEXT NOT NULL,
                source_url TEXT, created_at INTEGER NOT NULL, joins_wheel_at INTEGER NOT NULL, next_review_at INTEGER,
                ladder_step INTEGER NOT NULL DEFAULT 0 CHECK (ladder_step >= 0), learned_at INTEGER,
                CHECK ((next_review_at IS NULL) <> (learned_at IS NULL))
            )
            """,
            """
            CREATE TABLE review (
                id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT, card_id TEXT NOT NULL REFERENCES card(id),
                reviewed_at INTEGER NOT NULL, recall TEXT NOT NULL CHECK (recall IN ('REMEMBERED', 'FORGOT')),
                ladder_step_before INTEGER NOT NULL CHECK (ladder_step_before >= 0)
            )
            """,
            "CREATE INDEX review_card_id ON review(card_id)",
        )
    }
}
