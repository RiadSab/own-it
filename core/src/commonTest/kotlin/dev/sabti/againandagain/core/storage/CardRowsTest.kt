package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.card.Review
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import dev.sabti.againandagain.core.storage.db.Review as ReviewRow

class CardRowsTest {
    @Test
    fun activeCardFromAChatMapsToARowAndBack() {
        val card = activeCard()

        val row = card.toRow()

        assertNull(row.source_url)
        assertEquals((DAY_ONE + 4.days).toEpochMilliseconds(), row.next_review_at)
        assertEquals(1L, row.ladder_step)
        assertNull(row.learned_at)
        assertEquals(card.copy(reviews = emptyList()), row.toCard(emptyList()))
    }

    @Test
    fun learnedCardFromALinkMapsToARowAndBack() {
        val card = activeCard().copy(
            source = CardSource.Link("https://docs.spring.io/spring-framework/reference/data-access/transaction.html"),
            schedule = CardSchedule.Learned(DAY_ONE + 200.days),
        )

        val row = card.toRow()

        assertEquals("https://docs.spring.io/spring-framework/reference/data-access/transaction.html", row.source_url)
        assertNull(row.next_review_at)
        assertEquals((DAY_ONE + 200.days).toEpochMilliseconds(), row.learned_at)
        assertEquals(card.copy(reviews = emptyList()), row.toCard(emptyList()))
    }

    @Test
    fun reviewRowMapsToAReview() {
        val row = reviewRow(recall = "FORGOT")

        assertEquals(Review(DAY_ONE + 1.days, Recall.FORGOT, ladderStepBefore = 2), row.toReview())
    }

    @Test
    fun everyRecallHasItsOwnText() {
        assertEquals(listOf("REMEMBERED", "FORGOT", "REVISED"), Recall.entries.map { it.toText() })
        Recall.entries.forEach { recall -> assertEquals(recall, reviewRow(recall = recall.toText()).toReview().recall) }
    }

    @Test
    fun unknownRecallTextIsAnError() {
        assertFailsWith<IllegalStateException> { reviewRow(recall = "MAYBE").toReview() }
    }

    private fun activeCard(): Card = Card(
        id = "card-1",
        topic = "SQL",
        question = "What does a covering index avoid?",
        answer = "Reading the table rows, because the index holds every column the query needs.",
        source = CardSource.Chat,
        createdAt = DAY_ONE,
        joinsWheelAt = DAY_ONE + 1.days,
        schedule = CardSchedule.Active(nextReviewAt = DAY_ONE + 4.days, ladderStep = 1),
    )

    private fun reviewRow(recall: String): ReviewRow = ReviewRow(
        id = 1,
        card_id = "card-1",
        reviewed_at = (DAY_ONE + 1.days).toEpochMilliseconds(),
        recall = recall,
        ladder_step_before = 2,
    )
}
