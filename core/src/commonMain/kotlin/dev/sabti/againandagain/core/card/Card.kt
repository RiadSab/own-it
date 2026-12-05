package dev.sabti.againandagain.core.card

import kotlin.time.Instant

/**
 * One piece of knowledge to revise: a question and the answer to remember.
 *
 * @property id unique and stable on every device, so that cards can be synced.
 * @property topic a short label such as "Spring transactions".
 * @property question the question the user is asked at each review.
 * @property answer the answer the user's reply is compared with.
 * @property source where the knowledge came from.
 * @property createdAt when the card was saved.
 * @property joinsWheelAt when the card joins the wheel: [createdAt] plus the delay, or the first review if it came earlier.
 * @property schedule whether the card is still on the wheel and when it is due.
 * @property reviews every review of the card, oldest first.
 * @property textsChangedAt when the topic, question, answer or source last changed.
 * @property scheduleChangedAt when the join time, schedule, reviews or chapter membership last changed.
 * @property kind a question card, or a chapter that holds several cards as one wheel item (D-078).
 * @property chapterId the chapter that holds this card, which then leaves the wheel; `null` for a card on its own.
 * @property parts the cards a chapter holds, oldest first, filled in when the wheel reads its items; empty otherwise.
 */
data class Card(
    val id: String,
    val topic: String,
    val question: String,
    val answer: String,
    val source: CardSource,
    val createdAt: Instant,
    val joinsWheelAt: Instant,
    val schedule: CardSchedule,
    val reviews: List<Review> = emptyList(),
    val textsChangedAt: Instant = createdAt,
    val scheduleChangedAt: Instant = createdAt,
    val kind: CardKind = CardKind.QUESTION,
    val chapterId: String? = null,
    val parts: List<Card> = emptyList(),
) {
    /** Whether this is a chapter, reviewed as a whole with all its parts. */
    val isChapter: Boolean get() = kind == CardKind.CHAPTER
}
