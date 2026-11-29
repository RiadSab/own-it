package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.NewCardProblem

/** The result of [Scheduler.create]. */
sealed interface NewCardResult {
    data class Created(val card: Card) : NewCardResult

    data class Invalid(val problems: List<NewCardProblem>) : NewCardResult
}

/** The result of [Scheduler.correctLastReview]. */
sealed interface CorrectionResult {
    data class Corrected(val card: Card) : CorrectionResult

    /** The card has never been reviewed, so there is nothing to correct. */
    data object NoReview : CorrectionResult
}

/** The result of [Scheduler.bringBack]. */
sealed interface BringBackResult {
    data class BroughtBack(val card: Card) : BringBackResult

    /** The card was not learned, so it is returned unchanged. */
    data class AlreadyOnWheel(val card: Card) : BringBackResult
}
