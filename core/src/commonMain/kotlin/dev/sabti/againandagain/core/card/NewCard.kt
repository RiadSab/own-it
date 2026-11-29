package dev.sabti.againandagain.core.card

/**
 * What the user or the assistant provides to create a card.
 *
 * @property topic a short label such as "Spring transactions".
 * @property question one short question that tests the key point.
 * @property answer the short answer to remember.
 * @property source where the knowledge came from.
 */
data class NewCard(
    val topic: String,
    val question: String,
    val answer: String,
    val source: CardSource = CardSource.Chat,
)

/** Returns the card with surrounding spaces removed from every text. */
fun NewCard.trimmed(): NewCard = NewCard(
    topic = topic.trim(),
    question = question.trim(),
    answer = answer.trim(),
    source = when (source) {
        is CardSource.Link -> CardSource.Link(source.url.trim())
        CardSource.Chat -> CardSource.Chat
    },
)

/** Returns every problem that prevents this card from being saved, or an empty list. */
fun NewCard.problems(): List<NewCardProblem> = buildList {
    if (topic.isBlank()) add(NewCardProblem.BLANK_TOPIC)
    if (question.isBlank()) add(NewCardProblem.BLANK_QUESTION)
    if (answer.isBlank()) add(NewCardProblem.BLANK_ANSWER)
    if (source is CardSource.Link && source.url.isBlank()) add(NewCardProblem.BLANK_SOURCE_URL)
}
