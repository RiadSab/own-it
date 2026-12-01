package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardDeletion

/** Cards and permanent deletion marks exchanged by sync. Settings never belong here (D-053). */
data class CardChanges(val cards: List<Card> = emptyList(), val deletions: List<CardDeletion> = emptyList())
