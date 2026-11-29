package dev.sabti.againandagain.core.card

/** A reason why a [NewCard] cannot become a card. */
enum class NewCardProblem {
    BLANK_TOPIC,
    BLANK_QUESTION,
    BLANK_ANSWER,
    BLANK_SOURCE_URL,
}
