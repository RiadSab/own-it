package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import kotlin.time.Instant

/**
 * Returns the cards due at [now] in the order of the wheel: the longest-waiting review first,
 * then the oldest card, then by id so that the order is always the same.
 */
fun List<Card>.dueAt(now: Instant): List<Card> = filter { it.statusAt(now) == CardStatus.DUE }
    .sortedWith(wheelOrder)

/**
 * Returns the cards on the wheel whose review comes before [moment], in the order of the wheel,
 * for example every card due before the end of today (D-031).
 */
fun List<Card>.dueBefore(moment: Instant): List<Card> = filter { card ->
    val nextReviewAt = card.nextReviewAtOrNull()
    nextReviewAt != null && nextReviewAt < moment
}.sortedWith(wheelOrder)

/** How many cards the half-wheel shows ahead of the pointer, the card under the pointer included (D-037). */
const val WHEEL_QUEUE_SIZE = 7

/**
 * Returns the cards the half-wheel shows from the pointer on (D-037): the cards due at [now] in the order of the
 * wheel, then the next upcoming ones by review time, waiting cards included, [count] at most. Learned cards are
 * left out.
 */
fun List<Card>.wheelQueueAt(now: Instant, count: Int = WHEEL_QUEUE_SIZE): List<Card> {
    val due = dueAt(now)
    val upcoming = filter { it.statusAt(now) == CardStatus.WAITING || it.statusAt(now) == CardStatus.SCHEDULED }
        .sortedWith(wheelOrder)
    return (due + upcoming).take(count)
}

/** Returns the card the wheel points at, or `null` when nothing is due at [now]. */
fun List<Card>.nextAt(now: Instant): Card? = dueAt(now).firstOrNull()

private val wheelOrder: Comparator<Card> = compareBy<Card> { it.nextReviewAtOrNull() }
    .thenBy { it.createdAt }
    .thenBy { it.id }

private fun Card.nextReviewAtOrNull(): Instant? = (schedule as? CardSchedule.Active)?.nextReviewAt
