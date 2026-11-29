package dev.sabti.againandagain.core.card

import kotlin.time.Instant

/** Where a card stands on the review ladder. */
sealed interface CardSchedule {
    /**
     * The card is on the wheel.
     *
     * @property nextReviewAt when the card is due.
     * @property ladderStep how many reviews in a row the user has remembered, which is the index of the next gap.
     */
    data class Active(val nextReviewAt: Instant, val ladderStep: Int = 0) : CardSchedule

    /** The card was remembered at the end of the longest gap and left the wheel. */
    data class Learned(val learnedAt: Instant) : CardSchedule
}
