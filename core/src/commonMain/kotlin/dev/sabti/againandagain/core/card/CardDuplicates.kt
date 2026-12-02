package dev.sabti.againandagain.core.card

/**
 * Finds an identical question and answer under the same topic, regardless of the source.
 * Inner whitespace, case and punctuation are preserved because technical examples may depend on them.
 * Existing cards are considered oldest first so retries consistently reuse the same id.
 */
fun List<Card>.duplicateOf(candidate: Card): Card? = sortedWith(compareBy<Card> { it.createdAt }.thenBy { it.id })
    .firstOrNull {
        it.topic.comparisonText() == candidate.topic.comparisonText() &&
            it.question.trim() == candidate.question.trim() && it.answer.trim() == candidate.answer.trim()
    }

/**
 * Finds cards that need a meaning comparison before saving: the same topic or the same question,
 * ignoring case and whitespace differences. This only finds candidates; it never merges their content.
 */
fun List<Card>.relatedTo(candidate: Card): List<Card> {
    val topic = candidate.topic.comparisonText()
    val question = candidate.question.comparisonText()
    return filter { it.topic.comparisonText() == topic || it.question.comparisonText() == question }
        .sortedWith(compareBy<Card> { it.createdAt }.thenBy { it.id })
}

private fun String.comparisonText(): String = trim().lowercase().split(WHITESPACE).joinToString(" ")

private val WHITESPACE = Regex("\\s+")
