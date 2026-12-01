package dev.sabti.againandagain.ui.wheel

/**
 * What the wheel screen shows.
 *
 * @property slots the cards on the half-wheel, each at its slot position.
 * @property dueCount how many cards are due now.
 * @property review the card under the pointer, when it is due.
 * @property nextReviewLabel when nothing is due, when the next review comes, for example "tomorrow".
 * @property cardCount how many cards the wheel holds, learned ones included.
 */
data class WheelUiState(
    val isLoading: Boolean = true,
    val slots: List<WheelSlot> = emptyList(),
    val dueCount: Int = 0,
    val review: ReviewCard? = null,
    val nextReviewLabel: String? = null,
    val cardCount: Int = 0,
    val mode: WheelMode = WheelMode.REVIEW,
    val browseIndex: Int = 0,
    val browsedCard: BrowsedCard? = null,
    val browseScrollRequest: BrowseScrollRequest = BrowseScrollRequest(),
)

/** Reviewing keeps the due order; browsing follows saved dates without changing schedules. */
enum class WheelMode { REVIEW, BROWSE }

/** The saved card selected while browsing. */
data class BrowsedCard(val card: ReviewCard, val savedDate: String, val status: String)

/** A navigation request, separate from the selection reported during a drag or fling. */
data class BrowseScrollRequest(val index: Int = 0, val sequence: Long = 0, val animated: Boolean = true)

/**
 * One card on the half-wheel (D-037).
 *
 * @property key stays the same while the card moves along the wheel, so its move can be animated.
 * @property position the slot relative to the pointer: 0 selected, positive below, negative above. In Review,
 * negative slots are cards just reviewed; in Browse, they are newer saved cards.
 * @property label a short note such as "due now", "tomorrow" or "remembered".
 */
data class WheelSlot(
    val key: String,
    val cardId: String,
    val topic: String,
    val label: String,
    val position: Int,
    val kind: SlotKind,
)

/** What a slot on the half-wheel holds. */
enum class SlotKind {
    /** The selected card under the pointer. */
    CURRENT,

    /** A card due now, waiting for its turn. */
    DUE,

    /** A card whose review comes later; shown dimmed. */
    UPCOMING,

    /** A card reviewed in this sitting and remembered. */
    REMEMBERED,

    /** A card reviewed in this sitting and forgotten. */
    FORGOT,

    /** A saved card being browsed, with no review action attached. */
    SAVED,
}

/**
 * The card being reviewed.
 *
 * @property isAnswerShown whether the user has revealed the saved answer.
 */
data class ReviewCard(
    val cardId: String,
    val topic: String,
    val question: String,
    val answer: String,
    val isAnswerShown: Boolean = false,
)
