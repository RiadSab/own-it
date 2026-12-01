package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class, ExperimentalPathApi::class)
class DataVersionWatcherTest {
    private val card = Card(
        id = "card-1",
        topic = "SQLite",
        question = "What does PRAGMA data_version tell?",
        answer = "Whether another connection committed since the last read on this connection.",
        source = CardSource.Chat,
        createdAt = DAY_ONE,
        joinsWheelAt = DAY_ONE + 1.days,
        schedule = CardSchedule.Active(nextReviewAt = DAY_ONE + 1.days),
    )

    @Test
    fun aCardSavedByAnotherProcessIsNoticedWithinTwoSeconds() = runTest {
        val folder = createTempDirectory("again-and-again-watch")
        try {
            val file = folder.resolve(DATABASE_FILE_NAME)
            createSqlDriver(file).use { app ->
                createSqlDriver(file).use { mcpServer ->
                    val dispatcher = StandardTestDispatcher(testScheduler)
                    val seen = mutableListOf<Unit>()
                    backgroundScope.launch {
                        DataVersionWatcher(file, dispatcher).changes.collect { seen += it }
                    }
                    runCurrent()

                    advanceTimeBy(5.seconds)
                    runCurrent()
                    assertEquals(0, seen.size, "nothing changed yet")

                    // The MCP server, another process, saves a card from a chat.
                    CardRepository(WheelDatabase(mcpServer), dispatcher).save(card)
                    advanceTimeBy(2.seconds)
                    runCurrent()
                    assertEquals(1, seen.size)

                    // Two quick changes between two checks give one signal: the app reloads once.
                    CardRepository(WheelDatabase(mcpServer), dispatcher).save(card.copy(topic = "SQLite WAL"))
                    SettingRepository(WheelDatabase(app), dispatcher).saveJoinDelay(2.days)
                    advanceTimeBy(2.seconds)
                    runCurrent()
                    assertEquals(2, seen.size)
                }
            }
        } finally {
            folder.deleteRecursively()
        }
    }
}
