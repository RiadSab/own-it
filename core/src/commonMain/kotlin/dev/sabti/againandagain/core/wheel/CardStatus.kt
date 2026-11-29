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
