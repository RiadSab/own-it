package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.card.CardKind
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import java.sql.DriverManager
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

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

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun databaseFromVersionTwoKeepsReviewsAndSettingsAndInitializesSyncMetadata() = runTest {
        val folder = createTempDirectory("again-and-again-migration-two")
        try {
            val file = folder.resolve(DATABASE_FILE_NAME)
            DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
                connection.createStatement().use { statement ->
                    VERSION_ONE_SCHEMA.forEach(statement::execute)
                    statement.execute("CREATE TABLE setting (key TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL)")
                    statement.execute("INSERT INTO setting VALUES ('join_delay_millis', '10800000')")
                    statement.execute(
                        "INSERT INTO card VALUES ('card-1', 'SQL', 'Question?', 'Answer.', NULL, " +
                            "1000, 86401000, 345601000, 1, NULL)",
                    )
                    statement.execute("INSERT INTO review VALUES (1, 'card-1', 86401000, 'REMEMBERED', 0)")
                    statement.execute("PRAGMA user_version = 2")
                }
            }
            createSqlDriver(file).use { driver ->
                val database = WheelDatabase(driver)
                val dispatcher = StandardTestDispatcher(testScheduler)
                val repository = CardRepository(database, dispatcher)
                val card = assertNotNull(repository.find("card-1"))
                assertEquals(Instant.fromEpochMilliseconds(1000), card.textsChangedAt)
                // Version 5 adds chapters (D-078): existing cards are question cards on their own.
                assertEquals(CardKind.QUESTION, card.kind)
                assertNull(card.chapterId)
                database.chapterQueries.saveDismissal("a,b", 1)
                assertEquals(listOf("a,b"), database.chapterQueries.selectDismissals().executeAsList())
                assertEquals(card.reviews.single().reviewedAt, card.scheduleChangedAt)
                assertEquals(3.hours, SettingRepository(database, dispatcher).joinDelay())
                assertEquals(listOf("card-1"), database.syncQueries.changesAfter(0).executeAsList())
                assertEquals(WheelDatabase.Schema.version, userVersion(file))
                assertEquals("REMEMBERED", database.cardQueries.selectReviewsOfCard(card.id).executeAsOne().recall)
                database.cardQueries.insertReview(card.id, 86402000, "REVISED", 1)
                assertEquals(listOf("REMEMBERED", "REVISED"), repository.find(card.id)?.reviews?.map { it.recall.name })
                repository.delete(card.id, Instant.fromEpochMilliseconds(90000000))
                assertEquals(90000000L, database.syncQueries.selectDeletion(card.id).executeAsOne().deleted_at)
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
