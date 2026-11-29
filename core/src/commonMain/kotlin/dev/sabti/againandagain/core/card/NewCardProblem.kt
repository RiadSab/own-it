package dev.sabti.againandagain.core.card

/** A reason why a [NewCard] cannot become a card. */
enum class NewCardProblem {
    /** The topic is empty or only spaces. */
    BLANK_TOPIC,

    /** The question is empty or only spaces. */
    BLANK_QUESTION,

    /** The answer is empty or only spaces. */
    BLANK_ANSWER,

    /** The source is a link, but its URL is empty or only spaces. */
    BLANK_SOURCE_URL,
}
