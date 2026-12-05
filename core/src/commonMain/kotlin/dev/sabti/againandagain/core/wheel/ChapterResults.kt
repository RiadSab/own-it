package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.ChapterProblem
import dev.sabti.againandagain.core.card.ChapterSuggestion

/** The result of [RevisionWheel.makeChapter]. */
sealed interface MakeChapterResult {
    /** The chapter was saved with its [Card.parts], which left the wheel. */
    data class Made(val chapter: Card) : MakeChapterResult

    /** Nothing changed, because of [problem]. */
    data class Invalid(val problem: ChapterProblem) : MakeChapterResult
}

/** The result of [RevisionWheel.splitChapter]. */
sealed interface SplitChapterResult {
    /** The chapter is gone and its [cards] are back on the wheel, with the chapter's schedule. */
    data class Split(val cards: List<Card>) : SplitChapterResult

    /** The card exists but is not a chapter. */
    data object NotAChapter : SplitChapterResult

    /** No card has this id. */
    data object CardNotFound : SplitChapterResult
}

/** The result of [RevisionWheel.renameChapter]. */
sealed interface RenameChapterResult {
    /** The chapter has its new name. */
    data class Renamed(val chapter: Card) : RenameChapterResult

    /** Nothing changed: the name is blank, or the card is not a chapter. */
    data object Invalid : RenameChapterResult

    /** No card has this id. */
    data object CardNotFound : RenameChapterResult
}

/** The result of [RevisionWheel.suggestChapter]. */
sealed interface SuggestChapterResult {
    /** The suggestion waits in the app for the user to accept or dismiss it. */
    data class Suggested(val suggestion: ChapterSuggestion) : SuggestChapterResult

    /** Nothing was stored, because of [problem]. */
    data class Invalid(val problem: ChapterProblem) : SuggestChapterResult
}
