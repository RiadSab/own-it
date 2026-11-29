package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.card.Card

/** The result of [CardRepository.update]. */
sealed interface CardUpdate {
    data class Saved(val card: Card) : CardUpdate

    /** The change returned `null`, so the stored card was kept as it is. */
    data class Unchanged(val card: Card) : CardUpdate

    data object NotFound : CardUpdate
}
