package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.Card

/** An in-memory receipt for undoing exactly one review, without reverting later edits or reviews. */
class ReviewUndo internal constructor(internal val before: Card, val reviewed: Card)

/** The result of reviewing a due card from the app. */
sealed interface ReviewDueResult {
    /** The review was saved and can be undone with this receipt. */
    data class Reviewed(val undo: ReviewUndo) : ReviewDueResult

    /** The card is no longer due; no review was written. */
    data object NotDue : ReviewDueResult

    /** The saved source differs from the reading opened by the user. */
    data object SourceChanged : ReviewDueResult

    /** The card was deleted. */
    data object CardNotFound : ReviewDueResult
}

/** The result of attempting to undo a review. */
sealed interface UndoReviewResult {
    /** The original schedule and history were restored, preserving the current card text. */
    data class Undone(val card: Card) : UndoReviewResult

    /** A later schedule change makes this receipt stale. Nothing was changed. */
    data object Changed : UndoReviewResult

    /** The card was deleted and is not restored. */
    data object CardNotFound : UndoReviewResult
}
