package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.card.Card

/** The result of [CardRepository.update]. */
sealed interface CardUpdate {
    /** The changed card was saved. */
    data class Saved(val card: Card) : CardUpdate

    /** The change returned `null`, so the stored card was kept as it is. */
    data class Unchanged(val card: Card) : CardUpdate

    /** No card has this id, so nothing was changed. */
    data object NotFound : CardUpdate
}
