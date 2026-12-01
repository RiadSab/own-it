package dev.sabti.againandagain.ui

/** The screens of the app. */
sealed interface Destination {
    /** The half-wheel with the review panel; the home screen. */
    data object Wheel : Destination

    /** A new card. [visit] tells visits apart, so each one starts with an empty form. */
    data class AddCard(val visit: Int) : Destination

    /** An existing card. [visit] tells visits apart, so each one loads the card again. */
    data class EditCard(val cardId: String, val visit: Int) : Destination

    /** Every card with its status. */
    data object AllCards : Destination

    /** The join delay. */
    data object Settings : Destination
}
