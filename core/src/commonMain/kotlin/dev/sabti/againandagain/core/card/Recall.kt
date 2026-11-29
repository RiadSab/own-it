package dev.sabti.againandagain.core.card

/** The answer to a review: did the user remember the card? */
enum class Recall {
    /** The user knew the key point of the answer. */
    REMEMBERED,

    /** The user missed the key point, or did not know. */
    FORGOT,
}
