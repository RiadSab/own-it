package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.Card

/** The most cards that `asked_before` returns at once (D-028). */
const val MAX_CANDIDATES = 20

/** Keywords shorter than this match too many cards to be useful, so they are ignored. */
const val MIN_KEYWORD_LENGTH = 2

/**
 * Returns the cards whose topic, question or answer, or those of a chapter's parts, contains any of the [keywords], ignoring case (D-028).
 *
 * Cards that match more keywords come first, then the most recent ones. At most [limit] cards are returned.
 */
fun List<Card>.matching(keywords: List<String>, limit: Int = MAX_CANDIDATES): List<Card> {
    val terms = keywords.map { it.trim().lowercase() }.filter { it.length >= MIN_KEYWORD_LENGTH }.distinct()
    if (terms.isEmpty()) return emptyList()

    return map { card -> card to card.searchableText().let { text -> terms.count { it in text } } }
        .filter { (_, score) -> score > 0 }
        .sortedWith(
            compareByDescending<Pair<Card, Int>> { (_, score) -> score }
                .thenByDescending { (card, _) -> card.createdAt }
                .thenBy { (card, _) -> card.id },
        )
        .take(limit)
        .map { (card, _) -> card }
}

// A chapter is found through its parts too (D-078).
private fun Card.searchableText(): String =
    (listOf("$topic\n$question\n$answer") + parts.map { it.searchableText() }).joinToString("\n").lowercase()
