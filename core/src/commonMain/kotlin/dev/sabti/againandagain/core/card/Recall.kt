package dev.sabti.againandagain.core.card

/** The outcome the user recorded for a review. */
enum class Recall {
    /** The user knew the key point of the answer. */
    REMEMBERED,

    /** The user missed the key point, or did not know. */
    FORGOT,

    /** The user finished reading the linked material. */
    REVISED,
}
