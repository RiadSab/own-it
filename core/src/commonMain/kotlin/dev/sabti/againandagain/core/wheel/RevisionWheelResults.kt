package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.NewCardProblem

/** The result of [RevisionWheel.add]. */
sealed interface AddCardResult {
    /** The card was saved and joins the wheel after the delay. */
    data class Added(val card: Card) : AddCardResult

    /** Nothing was saved, for every reason in [problems]. */
    data class Invalid(val problems: List<NewCardProblem>) : AddCardResult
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
