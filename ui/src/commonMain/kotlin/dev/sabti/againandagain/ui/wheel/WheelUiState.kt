package dev.sabti.againandagain.ui.wheel

import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.ui.chapter.ChapterDraft
import dev.sabti.againandagain.ui.chapter.ChapterSuggestionUi

/** The single saved-card wheel and the card selected under its pointer. */
data class WheelUiState(
    val isLoading: Boolean = true,
    val slots: List<WheelSlot> = emptyList(),
    val dueCount: Int = 0,
    val cardCount: Int = 0,
    val selectedIndex: Int = 0,
    val selectedCard: SelectedCard? = null,
    val nextReviewLabel: String? = null,
    val notice: ReviewNotice? = null,
    val scrollRequest: WheelScrollRequest = WheelScrollRequest(),
    val chapterSuggestion: ChapterSuggestionUi? = null,
    val chapterDraft: ChapterDraft? = null,
) {
    /** When nothing is due, the wheel rests before the saved cards without selecting one. */
    val savedCardOffset: Int get() = if (cardCount > 0 && dueCount == 0) 1 else 0
    val positionCount: Int get() = cardCount + savedCardOffset
}

/** A saved card can be read at any time, and graded when it is due. */
data class SelectedCard(
    val card: ReviewCard,
    val savedDate: String,
    val status: String,
    val canReview: Boolean = false,
    val reviewStatus: String = "",
    val readingHint: String = "You can read this card now. Grading is available when it is due.",
)

/** Navigation is separate from the selection reported during a drag or fling. */
data class WheelScrollRequest(val index: Int = 0, val sequence: Long = 0, val animated: Boolean = true)

/** A saved card at a position relative to the pointer, with positive positions below it. */
data class WheelSlot(
    val key: String,
    val cardId: String,
    val topic: String,
    val label: String,
    val position: Int,
    val kind: SlotKind,
)

/** The selected card, another due card, or another saved card. */
enum class SlotKind { CURRENT, DUE, SAVED }

/**
 * The question and saved answer, revealed only on request.
 *
 * @property parts the questions and answers of a chapter, asked together (D-078); empty for a single card.
 */
data class ReviewCard(
    val cardId: String,
    val topic: String,
    val question: String,
    val answer: String,
    val isAnswerShown: Boolean = false,
    val reading: CardSource.Link? = null,
    val readingOpened: Boolean = false,
    val parts: List<ChapterPart> = emptyList(),
)

/** One question of a chapter and its saved answer. */
data class ChapterPart(val question: String, val answer: String)

/** Feedback for the latest action; its id prevents an old dismiss or Undo from affecting a new review. */
data class ReviewNotice(val id: Long, val message: String, val canUndo: Boolean = false)
