package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.DAY_ONE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class WheelOrderTest {
    private val now = DAY_ONE + 10.days

    @Test
    fun cardIsWaitingUntilItJoinsTheWheel() {
        val card = card(joinsWheelAt = now + 1.hours, nextReviewAt = now + 1.hours)

        assertEquals(CardStatus.WAITING, card.statusAt(now))
    }

    @Test
    fun cardIsDueFromItsReviewTimeOn() {
        assertEquals(CardStatus.DUE, card(nextReviewAt = now).statusAt(now))
        assertEquals(CardStatus.DUE, card(nextReviewAt = now - 3.days).statusAt(now))
    }

    @Test
    fun cardIsScheduledBeforeItsReviewTime() {
        assertEquals(CardStatus.SCHEDULED, card(nextReviewAt = now + 1.hours).statusAt(now))
    }

    @Test
    fun learnedCardIsLearned() {
        val card = card(nextReviewAt = now).copy(schedule = CardSchedule.Learned(now - 1.days))

        assertEquals(CardStatus.LEARNED, card.statusAt(now))
    }

    @Test
    fun wheelShowsOnlyDueCardsWithTheLongestWaitingFirst() {
        val dueYesterday = card(id = "b", nextReviewAt = now - 1.days)
        val dueLastWeek = card(id = "c", nextReviewAt = now - 7.days)
        val dueNow = card(id = "a", nextReviewAt = now)
        val notDueYet = card(id = "d", nextReviewAt = now + 1.days)
        val waiting = card(id = "e", joinsWheelAt = now + 1.hours, nextReviewAt = now + 1.hours)
        val learned = card(id = "f", nextReviewAt = now - 30.days).copy(schedule = CardSchedule.Learned(now))

        val wheel = listOf(dueYesterday, notDueYet, learned, dueNow, waiting, dueLastWeek)

        assertEquals(listOf("c", "b", "a"), wheel.dueAt(now).map { it.id })
        assertEquals("c", wheel.nextAt(now)?.id)
    }

    @Test
    fun cardsDueAtTheSameTimeAreOrderedByAgeThenById() {
        val newer = card(id = "a", createdAgo = 2.days, nextReviewAt = now)
        val olderB = card(id = "b", createdAgo = 5.days, nextReviewAt = now)
        val olderA = card(id = "a2", createdAgo = 5.days, nextReviewAt = now)

        assertEquals(listOf("a2", "b", "a"), listOf(newer, olderB, olderA).dueAt(now).map { it.id })
    }

    @Test
    fun dueBeforeIncludesCardsThatComeDueLaterAndWaitingCards() {
        val endOfDay = now + 8.hours
        val dueEarlier = card(id = "a", nextReviewAt = now - 1.days)
        val dueThisAfternoon = card(id = "b", nextReviewAt = now + 6.hours)
        val joinsThisEvening = card(id = "c", joinsWheelAt = now + 7.hours, nextReviewAt = now + 7.hours)
        val dueTomorrow = card(id = "d", nextReviewAt = endOfDay)
        val learned = card(id = "e", nextReviewAt = now).copy(schedule = CardSchedule.Learned(now))

        val result = listOf(dueTomorrow, joinsThisEvening, learned, dueThisAfternoon, dueEarlier).dueBefore(endOfDay)

        assertEquals(listOf("a", "b", "c"), result.map { it.id })
    }

    @Test
    fun wheelQueueShowsDueCardsFirstThenTheNextUpcomingOnes() {
        val dueLastWeek = card(id = "a", nextReviewAt = now - 7.days)
        val dueNow = card(id = "b", nextReviewAt = now)
        val tomorrow = card(id = "c", nextReviewAt = now + 1.days)
        val waiting = card(id = "d", joinsWheelAt = now + 2.hours, nextReviewAt = now + 2.hours)
        val nextWeek = card(id = "e", nextReviewAt = now + 7.days)
        val learned = card(id = "f", nextReviewAt = now).copy(schedule = CardSchedule.Learned(now))
        val cards = listOf(nextWeek, learned, tomorrow, dueNow, waiting, dueLastWeek)

        assertEquals(listOf("a", "b", "d", "c", "e"), cards.wheelQueueAt(now).map { it.id })
        assertEquals(listOf("a", "b", "d"), cards.wheelQueueAt(now, count = 3).map { it.id })
    }

    @Test
    fun wheelQueueHoldsSevenCardsByDefault() {
        val many = (1..20).map { card(id = "card-$it", nextReviewAt = now + it.hours) }

        assertEquals(WHEEL_QUEUE_SIZE, many.wheelQueueAt(now).size)
        assertEquals(7, WHEEL_QUEUE_SIZE)
    }

    @Test
    fun wheelPointsAtNothingWhenNoCardIsDue() {
        assertNull(listOf(card(nextReviewAt = now + 1.days)).nextAt(now))
        assertNull(emptyList<Card>().nextAt(now))
    }

    private fun card(
        id: String = "card-1",
        createdAgo: Duration = 9.days,
        joinsWheelAt: Instant = now - createdAgo + 1.days,
        nextReviewAt: Instant,
    ): Card = Card(
        id = id,
        topic = "Kotlin",
        question = "What does `inline` do?",
        answer = "It copies the function body into each call site.",
        source = CardSource.Chat,
        createdAt = now - createdAgo,
        joinsWheelAt = joinsWheelAt,
        schedule = CardSchedule.Active(nextReviewAt = nextReviewAt),
    )
}
