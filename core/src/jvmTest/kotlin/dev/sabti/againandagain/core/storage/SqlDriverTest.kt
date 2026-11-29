package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days

class SqlDriverTest {
    private val card = Card(
        id = "card-1",
        topic = "SQLite",
        question = "What does WAL mode change?",
        answer = "Writers append to a log, so readers do not block writers.",
        source = CardSource.Chat,
        createdAt = DAY_ONE,
        joinsWheelAt = DAY_ONE + 1.days,
        schedule = CardSchedule.Active(nextReviewAt = DAY_ONE + 1.days),
    )

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun databaseFileIsCreatedWithItsFolderAndKeepsCardsAfterReopening() = runTest {
        val folder = createTempDirectory("again-and-again-test")
        val file = folder.resolve("data").resolve(DATABASE_FILE_NAME)
        try {
            createSqlDriver(file).use { driver ->
                CardRepository(WheelDatabase(driver), StandardTestDispatcher(testScheduler)).save(card)
            }
            assertTrue(Files.exists(file))

            val reopened = createSqlDriver(file).use { driver ->
                CardRepository(WheelDatabase(driver), StandardTestDispatcher(testScheduler)).find(card.id)
            }

            assertEquals(card, reopened)
        } finally {
            folder.deleteRecursively()
        }
    }
}
