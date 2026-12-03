package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.NewCard
import dev.sabti.againandagain.core.card.NewCardProblem
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.card.Review
import dev.sabti.againandagain.core.card.problems
import dev.sabti.againandagain.core.card.trimmed
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * The scheduling rules of the wheel. Every function is pure: it takes the current time and returns a new card.
 *
 * @property gaps the review ladder: the gap after each review in a row that the user remembers.
 * @property gapAfterForgetting the gap after a review that the user forgot.
 */
class Scheduler(
    val gaps: List<Duration> = DEFAULT_GAPS,
    val gapAfterForgetting: Duration = DEFAULT_GAP_AFTER_FORGETTING,
) {
    init {
        require(gaps.isNotEmpty()) { "The review ladder needs at least one gap." }
    }

    /** Creates a card that joins the wheel after [joinDelay], or explains why [newCard] is not valid. */
    fun create(newCard: NewCard, id: String, now: Instant, joinDelay: Duration = DEFAULT_JOIN_DELAY): NewCardResult {
        val card = newCard.trimmed()
        val problems = card.problems()
        if (problems.isNotEmpty()) return NewCardResult.Invalid(problems)

        val joinsWheelAt = now + joinDelay
        return NewCardResult.Created(
            Card(
                id = id,
                topic = card.topic,
                question = card.question,
                answer = card.answer,
                source = card.source,
                createdAt = now,
                joinsWheelAt = joinsWheelAt,
                schedule = CardSchedule.Active(nextReviewAt = joinsWheelAt),
            ),
        )
    }

    /**
     * Replaces the texts of [card] with those of [texts], keeping its schedule and its reviews (D-040),
     * or explains why [texts] are not valid.
     */
    fun edit(card: Card, texts: NewCard): EditResult {
        val trimmed = texts.trimmed()
        val problems = trimmed.problems()
        if (problems.isNotEmpty()) return EditResult.Invalid(problems)

        return EditResult.Edited(
            card.copy(
                topic = trimmed.topic,
                question = trimmed.question,
                answer = trimmed.answer,
                source = trimmed.source,
            ),
        )
    }

    /** Returns whether [delay] can be used as the join delay: from no wait at all up to [MAX_JOIN_DELAY]. */
    fun isValidJoinDelay(delay: Duration): Boolean = delay >= Duration.ZERO && delay <= MAX_JOIN_DELAY

    /**
     * Records a review made at [now] and reschedules the card from that moment.
     *
     * A review of a learned card brings it back first. A review before the card joined the wheel makes it join.
     */
    fun review(card: Card, recall: Recall, now: Instant): Card {
        val ladderStepBefore = when (val schedule = card.schedule) {
            is CardSchedule.Active -> schedule.ladderStep
            is CardSchedule.Learned -> 0
        }
        return card.copy(
            joinsWheelAt = minOf(card.joinsWheelAt, now),
            schedule = scheduleAfter(recall, ladderStepBefore, now),
            reviews = card.reviews + Review(reviewedAt = now, recall = recall, ladderStepBefore = ladderStepBefore),
        )
    }

    /** Changes the answer of the last review and reschedules the card from the date of that review. */
    fun correctLastReview(card: Card, recall: Recall): CorrectionResult {
        val last = card.reviews.lastOrNull() ?: return CorrectionResult.NoReview
        val corrected = last.copy(recall = recall)
        return CorrectionResult.Corrected(
            card.copy(
                schedule = scheduleAfter(recall, last.ladderStepBefore, last.reviewedAt),
                reviews = card.reviews.dropLast(1) + corrected,
            ),
        )
    }

    /** Puts a learned card back on the wheel, due at [now] and at the bottom of the ladder. */
    fun bringBack(card: Card, now: Instant): BringBackResult = when (card.schedule) {
        is CardSchedule.Active -> BringBackResult.AlreadyOnWheel(card)

        is CardSchedule.Learned -> BringBackResult.BroughtBack(
            card.copy(schedule = CardSchedule.Active(nextReviewAt = now)),
        )
    }

    private fun scheduleAfter(recall: Recall, ladderStepBefore: Int, reviewedAt: Instant): CardSchedule =
        when (recall) {
            Recall.FORGOT -> CardSchedule.Active(nextReviewAt = reviewedAt + gapAfterForgetting)

            Recall.REVISED -> CardSchedule.Active(
                nextReviewAt = reviewedAt + gaps[(ladderStepBefore - 1).coerceIn(gaps.indices)],
                ladderStep = ladderStepBefore,
            )

            Recall.REMEMBERED -> if (ladderStepBefore >= gaps.size) {
                CardSchedule.Learned(learnedAt = reviewedAt)
            } else {
                CardSchedule.Active(
                    nextReviewAt = reviewedAt + gaps[ladderStepBefore],
                    ladderStep = ladderStepBefore + 1,
                )
            }
        }

    companion object {
        /** A new card joins the wheel one day after it is saved, unless the settings say otherwise (D-022). */
        val DEFAULT_JOIN_DELAY: Duration = 1.days

        /** The longest join delay the settings accept. */
        val MAX_JOIN_DELAY: Duration = 30.days

        /** The review ladder: 3, 7, 14, 30, then 60 days (D-021). */
        val DEFAULT_GAPS: List<Duration> = listOf(3.days, 7.days, 14.days, 30.days, 60.days)

        /** A forgotten card comes back the next day (D-021). */
        val DEFAULT_GAP_AFTER_FORGETTING: Duration = 1.days
    }
}
