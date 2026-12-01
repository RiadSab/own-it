package dev.sabti.againandagain.core.storage

import app.cash.sqldelight.db.SqlDriver
import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.card.Review
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class CardRepositoryTest {
    private val driver: SqlDriver = createTestSqlDriver()

    @AfterTest
    fun closeDriver() {
        driver.close()
    }

    @Test
    fun savedCardIsFoundWithItsReviews() = runRepositoryTest { repository ->
        val card = card("card-1").copy(
            reviews = listOf(
                Review(DAY_ONE + 1.days, Recall.FORGOT, ladderStepBefore = 0),
                Review(DAY_ONE + 2.days, Recall.REMEMBERED, ladderStepBefore = 0),
            ),
        )

        repository.save(card)

        assertEquals(card, repository.find("card-1"))
    }

    @Test
    fun unknownIdIsNotFound() = runRepositoryTest { repository ->
        assertNull(repository.find("missing"))
    }

    @Test
    fun savingAgainReplacesTheCardAndItsReviews() = runRepositoryTest { repository ->
        val first = card("card-1").copy(reviews = listOf(Review(DAY_ONE + 1.days, Recall.REMEMBERED, 0)))
        repository.save(first)
        val corrected = first.copy(
            schedule = CardSchedule.Active(nextReviewAt = DAY_ONE + 2.days, ladderStep = 0),
            reviews = listOf(Review(DAY_ONE + 1.days, Recall.FORGOT, 0)),
        )

        repository.save(corrected)

        assertEquals(corrected, repository.find("card-1"))
        assertEquals(listOf(corrected), repository.all())
    }

    @Test
    fun allReturnsEveryCardOldestFirstWithItsOwnReviews() = runRepositoryTest { repository ->
        val newer = card("b", createdAt = DAY_ONE + 1.days).copy(
            reviews = listOf(Review(DAY_ONE + 3.days, Recall.REMEMBERED, 0)),
        )
        val learned = card("c", createdAt = DAY_ONE + 2.days).copy(
            source = CardSource.Link("https://kotlinlang.org/docs/coroutines-basics.html"),
            schedule = CardSchedule.Learned(DAY_ONE + 90.days),
        )
        val older = card("a", createdAt = DAY_ONE).copy(
            reviews = listOf(
                Review(DAY_ONE + 1.days, Recall.FORGOT, 0),
                Review(DAY_ONE + 2.days, Recall.REMEMBERED, 0),
            ),
        )
        listOf(newer, learned, older).forEach { repository.save(it) }

        assertEquals(listOf(older, newer, learned), repository.all())
    }

    @Test
    fun cardsSurviveReopeningTheDatabase() = runRepositoryTest { repository ->
        repository.save(card("card-1"))

        val reopened = CardRepository(WheelDatabase(driver), StandardTestDispatcher(testScheduler))

        assertEquals(card("card-1"), reopened.find("card-1"))
    }

    @Test
    fun updateSavesTheChangedCard() = runRepositoryTest { repository ->
        repository.save(card("card-1"))

        val update = repository.update("card-1") { it.copy(topic = "Structured concurrency") }

        assertEquals(CardUpdate.Saved(card("card-1").copy(topic = "Structured concurrency")), update)
        assertEquals("Structured concurrency", repository.find("card-1")?.topic)
    }

    @Test
    fun updateKeepsTheCardWhenTheChangeReturnsNull() = runRepositoryTest { repository ->
        repository.save(card("card-1"))

        assertEquals(CardUpdate.Unchanged(card("card-1")), repository.update("card-1") { null })
        assertEquals(card("card-1"), repository.find("card-1"))
    }

    @Test
    fun updateOfAnUnknownCardIsNotFound() = runRepositoryTest { repository ->
        assertEquals(CardUpdate.NotFound, repository.update("missing") { it })
    }

    @Test
    fun deleteRemovesTheCardAndItsReviews() = runRepositoryTest { repository ->
        repository.save(card("card-1").copy(reviews = listOf(Review(DAY_ONE + 1.days, Recall.REMEMBERED, 0))))
        repository.save(card("card-2"))

        assertTrue(repository.delete("card-1"))

        assertNull(repository.find("card-1"))
        assertEquals(listOf("card-2"), repository.all().map { it.id })
        // Saving a card with the same id again starts without the old reviews.
        repository.save(card("card-1"))
        assertEquals(emptyList(), repository.find("card-1")?.reviews)
    }

    @Test
    fun deletingAnUnknownCardReportsIt() = runRepositoryTest { repository ->
        assertFalse(repository.delete("missing"))
    }

    private fun runRepositoryTest(block: suspend TestScope.(CardRepository) -> Unit) = runTest {
        block(CardRepository(WheelDatabase(driver), StandardTestDispatcher(testScheduler)))
    }

    private fun card(id: String, createdAt: Instant = DAY_ONE): Card = Card(
        id = id,
        topic = "Kotlin coroutines",
        question = "What does structured concurrency guarantee?",
        answer = "A parent coroutine completes only after all its children complete.",
        source = CardSource.Chat,
        createdAt = createdAt,
        joinsWheelAt = createdAt + 1.days,
        schedule = CardSchedule.Active(nextReviewAt = createdAt + 1.days),
    )
}
