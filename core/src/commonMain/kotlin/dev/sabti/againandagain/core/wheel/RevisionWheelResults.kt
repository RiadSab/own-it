package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.NewCardProblem
import dev.sabti.againandagain.core.reminder.ReminderSettings
import kotlin.time.Duration

/** The result of [RevisionWheel.add]. */
sealed interface AddCardResult {
    /** The card was saved and joins the wheel after the delay. */
    data class Added(val card: Card) : AddCardResult

    /** Nothing was saved, for every reason in [problems]. */
    data class Invalid(val problems: List<NewCardProblem>) : AddCardResult
}

/** The result of [RevisionWheel.remember], which checks for duplicates before creating a card. */
sealed interface RememberCardResult {
    /** A new card was saved. */
    data class Added(val card: Card) : RememberCardResult

    /** The question and answer already exist. Nothing, including the review schedule, changed. */
    data class AlreadySaved(val card: Card) : RememberCardResult

    /** Nothing was saved. Compare these cards before deciding whether the new concept is distinct. */
    data class NeedsComparison(val cards: List<Card>) : RememberCardResult

    /** Nothing was saved because the proposed card is invalid. */
    data class Invalid(val problems: List<NewCardProblem>) : RememberCardResult

    /** The proposed new id is already used or permanently deleted. Retry with a fresh id. */
    data object IdConflict : RememberCardResult
}

/** The result of [RevisionWheel.review]. */
sealed interface ReviewResult {
    /** The review was saved, and [card] carries the new schedule. */
    data class Reviewed(val card: Card) : ReviewResult

    /** No card has this id. */
    data object CardNotFound : ReviewResult
}

/** The result of [RevisionWheel.correctLastReview]. */
sealed interface CorrectReviewResult {
    /** The last review was replaced and saved, and [card] carries the new schedule. */
    data class Corrected(val card: Card) : CorrectReviewResult

    /** The card has never been reviewed, so there is nothing to correct. */
    data object NoReview : CorrectReviewResult

    /** No card has this id. */
    data object CardNotFound : CorrectReviewResult
}

/** The result of [RevisionWheel.bringBack]. */
sealed interface BringBackCardResult {
    /** The card is back on the wheel, due now, and saved. */
    data class BroughtBack(val card: Card) : BringBackCardResult

    /** The card was not learned, so it is returned unchanged. */
    data class AlreadyOnWheel(val card: Card) : BringBackCardResult

    /** No card has this id. */
    data object CardNotFound : BringBackCardResult
}

/** The result of [RevisionWheel.edit]. */
sealed interface EditCardResult {
    /** The new texts were saved; the schedule and the reviews are unchanged. */
    data class Edited(val card: Card) : EditCardResult

    /** Nothing was saved, for every reason in [problems]. */
    data class Invalid(val problems: List<NewCardProblem>) : EditCardResult

    /** No card has this id. */
    data object CardNotFound : EditCardResult
}

/** The result of [RevisionWheel.delete]. */
sealed interface DeleteCardResult {
    /** The card and its reviews are gone. */
    data object Deleted : DeleteCardResult

    /** No card has this id. */
    data object CardNotFound : DeleteCardResult
}

/** The result of [RevisionWheel.setJoinDelay]. */
sealed interface JoinDelayResult {
    /** The delay was saved and applies to cards created from now on. */
    data class Saved(val delay: Duration) : JoinDelayResult

    /** The delay is negative or longer than [Scheduler.MAX_JOIN_DELAY], so nothing was saved. */
    data object OutOfRange : JoinDelayResult
}

/** The result of [RevisionWheel.setReminderSettings]. */
sealed interface ReminderSettingsResult {
    /** The reminder was saved. */
    data class Saved(val settings: ReminderSettings) : ReminderSettingsResult

    /** The time is not between 00:00 and 23:59, so nothing was saved. */
    data object InvalidTime : ReminderSettingsResult
}
