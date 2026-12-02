package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.card.sampleNewCard
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.wheel.RememberCardResult
import dev.sabti.againandagain.core.wheel.RevisionWheel
import kotlinx.coroutines.CompletableDeferred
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

class RememberConcurrencyTest {
    @Test
    fun concurrentIdenticalCallsOnTwoConnectionsCreateExactlyOneCard() = withTwoWheels { wheels ->
        val start = CompletableDeferred<Unit>()
        val calls = List(20) { index ->
            async(Dispatchers.IO) {
                start.await()
                wheels[index % 2].remember(sampleNewCard())
            }
        }
        start.complete(Unit)
        val results = calls.awaitAll()
        assertEquals(1, results.count { it is RememberCardResult.Added })
        assertEquals(19, results.count { it is RememberCardResult.AlreadySaved })
        assertEquals(wheels[0].cards().single(), wheels[1].cards().single())
    }

    @Test
    fun concurrentNewQuestionsCannotBothSkipAComparisonUsingTheSameOldIds() = withTwoWheels { wheels ->
        val original = assertIs<RememberCardResult.Added>(wheels[0].remember(sampleNewCard())).card
        val start = CompletableDeferred<Unit>()
        val calls = wheels.mapIndexed { index, wheel ->
            async(Dispatchers.IO) {
                start.await()
                wheel.remember(sampleNewCard(question = "Different concept $index?"), setOf(original.id))
            }
        }
        start.complete(Unit)
        val results = calls.awaitAll()
        val added = results.filterIsInstance<RememberCardResult.Added>().single().card
        val blocked = results.filterIsInstance<RememberCardResult.NeedsComparison>().single()
        assertEquals(listOf(added), blocked.cards)
        assertEquals(2, wheels[0].cards().size)
        assertEquals(wheels[0].cards(), wheels[1].cards())
    }

    @OptIn(ExperimentalPathApi::class)
    private fun withTwoWheels(block: suspend kotlinx.coroutines.CoroutineScope.(List<RevisionWheel>) -> Unit) {
        val folder = createTempDirectory("again-and-again-remember")
        try {
            createSqlDriver(folder.resolve(DATABASE_FILE_NAME)).use { first ->
                createSqlDriver(folder.resolve(DATABASE_FILE_NAME)).use { second ->
                    val wheels = listOf(first, second).map { driver ->
                        val database = WheelDatabase(driver)
                        RevisionWheel(
                            CardRepository(database, Dispatchers.IO),
                            SettingRepository(database, Dispatchers.IO),
                            Clock.System,
                        )
                    }
                    runBlocking { block(wheels) }
                }
            }
        } finally {
            folder.deleteRecursively()
        }
    }
}
