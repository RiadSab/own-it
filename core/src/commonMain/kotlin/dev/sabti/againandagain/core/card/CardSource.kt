package dev.sabti.againandagain.core.card

/** Where the knowledge on a card came from. */
sealed interface CardSource {
    /** Saved from a conversation with an assistant, or typed by hand. */
    data object Chat : CardSource

    /** Taken from a page, such as documentation the user was reading. */
    data class Link(val url: String) : CardSource
}
