package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.NewCardProblem

/** The result of [Scheduler.create]. */
sealed interface NewCardResult {
    /** The card was created; it is not saved yet. */
    data class Created(val card: Card) : NewCardResult

    /** The card cannot be created, for every reason in [problems]. */
    data class Invalid(val problems: List<NewCardProblem>) : NewCardResult
}

/** The result of [Scheduler.correctLastReview]. */
sealed interface CorrectionResult {
    /** The last review now has the new answer, and the card is rescheduled from that review's date. */
    data class Corrected(val card: Card) : CorrectionResult

    /** The card has never been reviewed, so there is nothing to correct. */
    data object NoReview : CorrectionResult
}

/** The result of [Scheduler.bringBack]. */
sealed interface BringBackResult {
    /** The card is back on the wheel, due at once. */
    data class BroughtBack(val card: Card) : BringBackResult

    /** The card was not learned, so it is returned unchanged. */
    data class AlreadyOnWheel(val card: Card) : BringBackResult
}

/** The result of [Scheduler.edit]. */
sealed interface EditResult {
    /** The card has the new texts; it is not saved yet. */
    data class Edited(val card: Card) : EditResult

    /** The texts cannot be used, for every reason in [problems]. */
    data class Invalid(val problems: List<NewCardProblem>) : EditResult
}
