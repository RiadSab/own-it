package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.card.sampleNewCard
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.wheel.AddCardResult
import dev.sabti.againandagain.core.wheel.RevisionWheel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Clock

class SharedDatabaseFileTest {
    @OptIn(ExperimentalPathApi::class)
    @Test
    fun twoProcessesReviewingTheSameCardAtOnceLoseNoReview() {
        // Two drivers on one file stand for two processes, such as two assistant apps that each run the MCP server.
        val folder = createTempDirectory("again-and-again-shared")
        try {
            val file = folder.resolve(DATABASE_FILE_NAME)
            createSqlDriver(file).use { first ->
                createSqlDriver(file).use { second ->
                    val wheels = listOf(first, second).map { driver ->
                        WheelDatabase(driver).let { database ->
                            RevisionWheel(
                                CardRepository(database, Dispatchers.IO),
                                SettingRepository(database, Dispatchers.IO),
                                Clock.System,
                            )
                        }
                    }
                    runBlocking {
                        val card = assertIs<AddCardResult.Added>(wheels[0].add(sampleNewCard())).card

                        wheels.flatMap { wheel ->
                            List(REVIEWS_PER_PROCESS) {
                                async(Dispatchers.IO) { wheel.review(card.id, Recall.REMEMBERED) }
                            }
                        }.awaitAll()

                        assertEquals(2 * REVIEWS_PER_PROCESS, wheels[1].find(card.id)?.reviews?.size)
                    }
                }
            }
        } finally {
            folder.deleteRecursively()
        }
    }

    private companion object {
        const val REVIEWS_PER_PROCESS = 25
    }
}
