package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.NewCard
import dev.sabti.againandagain.core.card.NewCardProblem
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.reminder.ReminderSettings
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.CardUpdate
import dev.sabti.againandagain.core.storage.SettingRepository
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlin.uuid.Uuid

/**
 * The wheel as the apps and the MCP server use it: it applies the [scheduler]'s rules at the current time
 * and stores every change in the [repository], with the shared [settings].
 *
 * @param newId creates the id of a new card; random UUIDs keep ids unique across devices.
 */
class RevisionWheel(
    private val repository: CardRepository,
    private val settings: SettingRepository,
    private val clock: Clock,
    private val scheduler: Scheduler = Scheduler(),
    private val newId: () -> String = { Uuid.random().toString() },
) {
    /** Saves a new card, which joins the wheel after the join delay from the settings (D-038). */
    suspend fun add(newCard: NewCard): AddCardResult =
        when (val result = scheduler.create(newCard, id = newId(), now = now(), joinDelay = settings.joinDelay())) {
            is NewCardResult.Invalid -> AddCardResult.Invalid(result.problems)

            is NewCardResult.Created -> {
                repository.save(result.card)
                AddCardResult.Added(result.card)
            }
        }

    /**
     * Saves a card from a chat only after checking existing content. A related card must be compared
     * and included in [distinctFrom] before a different concept under that topic can be added.
     * Repeating identical content returns the original card without changing its schedule or history.
     */
    suspend fun remember(newCard: NewCard, distinctFrom: Set<String> = emptySet()): RememberCardResult =
        when (val result = scheduler.create(newCard, id = newId(), now = now(), joinDelay = settings.joinDelay())) {
            is NewCardResult.Invalid -> RememberCardResult.Invalid(result.problems)
            is NewCardResult.Created -> repository.remember(result.card, distinctFrom)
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

    /** Replaces the texts of a card, keeping its schedule and reviews (D-040). */
    suspend fun edit(id: String, texts: NewCard): EditCardResult {
        var problems = emptyList<NewCardProblem>()
        val update = repository.update(id) { card ->
            when (val result = scheduler.edit(card, texts)) {
                is EditResult.Edited -> result.card.copy(textsChangedAt = nextChangeTime(card.textsChangedAt))

                is EditResult.Invalid -> {
                    problems = result.problems
                    null
                }
            }
        }
        return when (update) {
            is CardUpdate.Saved -> EditCardResult.Edited(update.card)
            is CardUpdate.Unchanged -> EditCardResult.Invalid(problems)
            CardUpdate.NotFound -> EditCardResult.CardNotFound
        }
    }

    /** Deletes a card and its reviews (D-040). */
    suspend fun delete(id: String): DeleteCardResult =
        if (repository.delete(id, now())) DeleteCardResult.Deleted else DeleteCardResult.CardNotFound

    /** Returns the delay before a new card joins the wheel, shared by every process (D-038). */
    suspend fun joinDelay(): Duration = settings.joinDelay()

    /** Changes the join delay for cards created from now on. Cards already saved keep their join time. */
    suspend fun setJoinDelay(delay: Duration): JoinDelayResult {
        if (!scheduler.isValidJoinDelay(delay)) return JoinDelayResult.OutOfRange
        settings.saveJoinDelay(delay)
        return JoinDelayResult.Saved(delay)
    }

    /** Returns the daily reminder (D-047). */
    suspend fun reminderSettings(): ReminderSettings = settings.reminderSettings()

    /** Changes the daily reminder, unless its time is not a time of day. */
    suspend fun setReminderSettings(reminder: ReminderSettings): ReminderSettingsResult {
        if (!reminder.isValid()) return ReminderSettingsResult.InvalidTime
        settings.saveReminderSettings(reminder)
        return ReminderSettingsResult.Saved(reminder)
    }

    /** Records the answer to a review made now and reschedules the card. */
    suspend fun review(id: String, recall: Recall): ReviewResult {
        val now = now()
        return when (
            val update = repository.update(id) { card ->
                scheduler.review(card, recall, now).copy(scheduleChangedAt = nextChangeTime(card.scheduleChangedAt))
            }
        ) {
            is CardUpdate.Saved -> ReviewResult.Reviewed(update.card)
            is CardUpdate.Unchanged -> ReviewResult.Reviewed(update.card)
            CardUpdate.NotFound -> ReviewResult.CardNotFound
        }
    }

    /**
     * Records a due review and returns its Undo receipt. A reading review also checks that [openedUrl]
     * still matches the card's source inside the same write transaction.
     */
    suspend fun reviewDue(id: String, recall: Recall, openedUrl: String? = null): ReviewDueResult {
        var result: ReviewDueResult = ReviewDueResult.NotDue
        val update = repository.update(id) { card ->
            val now = now()
            if (card.statusAt(now) != CardStatus.DUE) return@update null
            if (recall == Recall.REVISED && (openedUrl == null || card.source != CardSource.Link(openedUrl))) {
                result = ReviewDueResult.SourceChanged
                return@update null
            }
            val reviewed = scheduler.review(card, recall, now)
                .copy(scheduleChangedAt = nextChangeTime(card.scheduleChangedAt))
            result = ReviewDueResult.Reviewed(ReviewUndo(card, reviewed))
            reviewed
        }
        return when (update) {
            CardUpdate.NotFound -> ReviewDueResult.CardNotFound
            else -> result
        }
    }

    /** Restores a review's previous schedule only if no later schedule change has occurred. */
    suspend fun undoReview(receipt: ReviewUndo): UndoReviewResult {
        val reviewed = receipt.reviewed
        val update = repository.update(reviewed.id) { current ->
            if (current.scheduleChangedAt != reviewed.scheduleChangedAt || current.schedule != reviewed.schedule ||
                current.reviews != reviewed.reviews || current.joinsWheelAt != reviewed.joinsWheelAt
            ) {
                return@update null
            }
            current.copy(
                schedule = receipt.before.schedule,
                joinsWheelAt = receipt.before.joinsWheelAt,
                reviews = receipt.before.reviews,
                scheduleChangedAt = nextChangeTime(current.scheduleChangedAt),
            )
        }
        return when (update) {
            is CardUpdate.Saved -> UndoReviewResult.Undone(update.card)
            is CardUpdate.Unchanged -> UndoReviewResult.Changed
            CardUpdate.NotFound -> UndoReviewResult.CardNotFound
        }
    }

    /** Replaces the answer of the card's last review, for example after a wrong grade, and reschedules the card. */
    suspend fun correctLastReview(id: String, recall: Recall): CorrectReviewResult {
        val update = repository.update(id) { card ->
            (scheduler.correctLastReview(card, recall) as? CorrectionResult.Corrected)?.card
                ?.copy(scheduleChangedAt = nextChangeTime(card.scheduleChangedAt))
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
                ?.copy(scheduleChangedAt = nextChangeTime(card.scheduleChangedAt))
        }
        return when (update) {
            is CardUpdate.Saved -> BringBackCardResult.BroughtBack(update.card)
            is CardUpdate.Unchanged -> BringBackCardResult.AlreadyOnWheel(update.card)
            CardUpdate.NotFound -> BringBackCardResult.CardNotFound
        }
    }

    // The database keeps milliseconds, so the wheel works in milliseconds too and a stored card equals the one returned.
    private fun now(): Instant = Instant.fromEpochMilliseconds(clock.now().toEpochMilliseconds())

    // Two taps in one millisecond, or a clock moved backwards, must still produce distinct local changes.
    private fun nextChangeTime(previous: Instant): Instant = maxOf(now(), previous + 1.milliseconds)
}
