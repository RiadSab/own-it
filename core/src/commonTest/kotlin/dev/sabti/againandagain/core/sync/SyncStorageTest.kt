package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardDeletion
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.createTestSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days

class SyncStorageTest {
    @Test
    fun changesUseSequencesRatherThanWallClockTimes() = runTest {
        createTestSqlDriver().use { driver ->
            val repository = CardRepository(WheelDatabase(driver), StandardTestDispatcher(testScheduler))
            repository.save(card("a"))
            val first = repository.changesSince()
            repository.save(card("b").copy(textsChangedAt = DAY_ONE - 1.days))
            assertEquals(listOf("b"), repository.changesSince(first.through).changes.cards.map { it.id })
            assertEquals(CardChanges(), repository.changesSince(repository.changesSince().through).changes)
        }
    }

    @Test
    fun receivedChangesSurviveReopeningAndAnIdenticalRetryAddsNoChanges() = runTest {
        createTestSqlDriver().use { driver ->
            val dispatcher = StandardTestDispatcher(testScheduler)
            val repository = CardRepository(WheelDatabase(driver), dispatcher)
            val input = CardChanges(listOf(card("a")))
            val first = repository.exchange(input)
            val reopened = CardRepository(WheelDatabase(driver), dispatcher)
            val retried = reopened.exchange(input, first.through)
            assertEquals(first.through, retried.through)
            assertEquals(CardChanges(), retried.changes)
            assertEquals(input.cards, reopened.all())
        }
    }

    @Test
    fun deletionTravelsBothWaysAndAnOfflineEditCannotResurrectIt() = runTest {
        createTestSqlDriver().use { desktopDriver ->
            createTestSqlDriver().use { phoneDriver ->
                val dispatcher = StandardTestDispatcher(testScheduler)
                val desktop = CardRepository(WheelDatabase(desktopDriver), dispatcher)
                val phone = CardRepository(WheelDatabase(phoneDriver), dispatcher)
                desktop.save(card("a"))
                val initial = desktop.changesSince()
                phone.exchange(initial.changes)
                phone.delete("a", DAY_ONE + 1.days)
                desktop.save(card("a").copy(answer = "Offline edit", textsChangedAt = DAY_ONE + 2.days))
                val reply = desktop.exchange(phone.changesSince().changes, initial.through)
                phone.exchange(reply.changes)
                assertNull(desktop.find("a"))
                assertNull(phone.find("a"))
                assertEquals(listOf(CardDeletion("a", DAY_ONE + 1.days)), reply.changes.deletions)
            }
        }
    }

    @Test
    fun aChangeDuringTheRequestRemainsPendingAfterTheCapturedCursor() = runTest {
        createTestSqlDriver().use { driver ->
            val repository = CardRepository(WheelDatabase(driver), StandardTestDispatcher(testScheduler))
            repository.save(card("a"))
            val upload = repository.changesSince()
            repository.save(card("b"))
            repository.exchange(CardChanges())
            assertEquals(listOf("b"), repository.changesSince(upload.through).changes.cards.map { it.id })
        }
    }

    private fun card(id: String): Card = Card(
        id,
        "SQL",
        "Why?",
        "Answer.",
        CardSource.Chat,
        DAY_ONE,
        DAY_ONE,
        CardSchedule.Active(DAY_ONE),
    )
}
