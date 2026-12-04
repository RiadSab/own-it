package dev.sabti.againandagain.ui.cards

/** What the list of every card shows. */
data class AllCardsUiState(val isLoading: Boolean = true, val cards: List<CardListItem> = emptyList())

/**
 * One card in the list.
 *
 * @property status where the card stands, for example "due now" or "next review in 3 days".
 * @property isDue whether the card can be reviewed now, which the list highlights.
 */
data class CardListItem(
    val cardId: String,
    val topic: String,
    val question: String,
    val status: String,
    val isDue: Boolean = false,
)
