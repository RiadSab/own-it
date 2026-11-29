package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import kotlin.time.Instant

/** Where a card stands at a given moment. */
enum class CardStatus {
    /** Saved, but the delay before joining the wheel has not passed yet. */
    WAITING,

    /** On the wheel, and its review time has come. */
    DUE,

    /** On the wheel, with its next review in the future. */
    SCHEDULED,

    /** Remembered at the end of the longest gap; no longer on the wheel. */
    LEARNED,
}

/** Returns where this card stands at [now]. */
fun Card.statusAt(now: Instant): CardStatus = when (val schedule = schedule) {
    is CardSchedule.Learned -> CardStatus.LEARNED

    is CardSchedule.Active -> when {
        now < joinsWheelAt -> CardStatus.WAITING
        schedule.nextReviewAt <= now -> CardStatus.DUE
        else -> CardStatus.SCHEDULED
    }
}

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

/** Returns the card the wheel points at, or `null` when nothing is due at [now]. */
fun List<Card>.nextAt(now: Instant): Card? = dueAt(now).firstOrNull()

private val wheelOrder: Comparator<Card> = compareBy<Card> { it.nextReviewAtOrNull() }
    .thenBy { it.createdAt }
    .thenBy { it.id }

private fun Card.nextReviewAtOrNull(): Instant? = (schedule as? CardSchedule.Active)?.nextReviewAt
