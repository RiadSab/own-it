package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.NewCard
import dev.sabti.againandagain.core.card.NewCardProblem
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.CardUpdate
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlin.uuid.Uuid

/**
 * The wheel as the apps and the MCP server use it: it applies the [scheduler]'s rules at the current time
 * and stores every change in the [repository].
 *
 * @param newId creates the id of a new card; random UUIDs keep ids unique across devices.
 */
class RevisionWheel(
    private val repository: CardRepository,
    private val clock: Clock,
    private val scheduler: Scheduler = Scheduler(),
    private val newId: () -> String = { Uuid.random().toString() },
) {
    /** Saves a new card, which joins the wheel after the scheduler's delay. */
    suspend fun add(newCard: NewCard): AddCardResult =
        when (val result = scheduler.create(newCard, id = newId(), now = now())) {
            is NewCardResult.Invalid -> AddCardResult.Invalid(result.problems)

            is NewCardResult.Created -> {
                repository.save(result.card)
                AddCardResult.Added(result.card)
            }
        }

    /** Returns the card the wheel points at now, or `null` when nothing is due. */
    suspend fun next(): Card? = repository.all().nextAt(now())

    /** Returns every card due now, in the order of the wheel. */
    suspend fun due(): List<Card> = repository.all().dueAt(now())

    /** Returns every card due before the end of today, in the time zone [utcOffset] away from UTC (D-031). */
    suspend fun dueToday(utcOffset: Duration): List<Card> = repository.all().dueBefore(endOfLocalDay(now(), utcOffset))

    /** Returns up to [MAX_CANDIDATES] cards that contain any of the [keywords] (D-028). */
    suspend fun search(keywords: List<String>): List<Card> = repository.all().matching(keywords)

    /** Returns the current time as the wheel sees it, in whole milliseconds. */
    fun currentTime(): Instant = now()

    /** Returns every card, learned ones included, oldest first. */
    suspend fun cards(): List<Card> = repository.all()

    /** Returns the card with this [id], or `null` when there is none. */
    suspend fun find(id: String): Card? = repository.find(id)

    /** Records the answer to a review made now and reschedules the card. */
    suspend fun review(id: String, recall: Recall): ReviewResult {
        val now = now()
        return when (val update = repository.update(id) { card -> scheduler.review(card, recall, now) }) {
            is CardUpdate.Saved -> ReviewResult.Reviewed(update.card)
            is CardUpdate.Unchanged -> ReviewResult.Reviewed(update.card)
            CardUpdate.NotFound -> ReviewResult.CardNotFound
        }
    }

    /** Replaces the answer of the card's last review, for example after a wrong grade, and reschedules the card. */
    suspend fun correctLastReview(id: String, recall: Recall): CorrectReviewResult {
        val update = repository.update(id) { card ->
            (scheduler.correctLastReview(card, recall) as? CorrectionResult.Corrected)?.card
        }
        return when (update) {
            is CardUpdate.Saved -> CorrectReviewResult.Corrected(update.card)
            is CardUpdate.Unchanged -> CorrectReviewResult.NoReview
            CardUpdate.NotFound -> CorrectReviewResult.CardNotFound
        }
    }

    /** Puts a learned card back on the wheel, due now. */
    suspend fun bringBack(id: String): BringBackCardResult {
        val now = now()
        val update = repository.update(id) { card ->
            (scheduler.bringBack(card, now) as? BringBackResult.BroughtBack)?.card
        }
        return when (update) {
            is CardUpdate.Saved -> BringBackCardResult.BroughtBack(update.card)
            is CardUpdate.Unchanged -> BringBackCardResult.AlreadyOnWheel(update.card)
            CardUpdate.NotFound -> BringBackCardResult.CardNotFound
        }
    }

    // The database keeps milliseconds, so the wheel works in milliseconds too and a stored card equals the one returned.
    private fun now(): Instant = Instant.fromEpochMilliseconds(clock.now().toEpochMilliseconds())
}

/** The result of [RevisionWheel.add]. */
sealed interface AddCardResult {
    data class Added(val card: Card) : AddCardResult

    data class Invalid(val problems: List<NewCardProblem>) : AddCardResult
}

/** The result of [RevisionWheel.review]. */
sealed interface ReviewResult {
    data class Reviewed(val card: Card) : ReviewResult

    data object CardNotFound : ReviewResult
}

/** The result of [RevisionWheel.correctLastReview]. */
sealed interface CorrectReviewResult {
    data class Corrected(val card: Card) : CorrectReviewResult

    /** The card has never been reviewed, so there is nothing to correct. */
    data object NoReview : CorrectReviewResult

    data object CardNotFound : CorrectReviewResult
}

/** The result of [RevisionWheel.bringBack]. */
sealed interface BringBackCardResult {
    data class BroughtBack(val card: Card) : BringBackCardResult

    /** The card was not learned, so it is returned unchanged. */
    data class AlreadyOnWheel(val card: Card) : BringBackCardResult

    data object CardNotFound : BringBackCardResult
}
