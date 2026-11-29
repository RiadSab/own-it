package dev.sabti.againandagain.core.card

import kotlin.time.Instant

/**
 * One review of a card.
 *
 * @property ladderStepBefore the card's ladder step just before this review, kept so that the review can be corrected.
 */
data class Review(val reviewedAt: Instant, val recall: Recall, val ladderStepBefore: Int)

/** The answer to a review: did the user remember the card? */
enum class Recall {
    REMEMBERED,
    FORGOT,
}
