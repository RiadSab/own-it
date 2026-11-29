package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.NewCardProblem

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
