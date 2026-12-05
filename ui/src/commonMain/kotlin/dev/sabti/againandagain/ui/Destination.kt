package dev.sabti.againandagain.ui

import dev.sabti.againandagain.ui.editor.CardDraft

/** The screens of the app. */
sealed interface Destination {
    /** The half-wheel with the review panel; the home screen. */
    data object Wheel : Destination

    /**
     * A popup above the wheel, empty or filled in with a [draft] such as a share. [visit] tells visits apart, so each one starts
     * with a fresh form.
     */
    data class AddCard(val visit: Int, val draft: CardDraft? = null) : Destination

    /** An existing card. [visit] tells visits apart, so each one loads the card again. */
    data class EditCard(val cardId: String, val visit: Int) : Destination

    /** Every card with its status. */
    data object AllCards : Destination

    /** The join delay. */
    data object Settings : Destination

    /** Connects the phone and computer over the local network. */
    data object Pairing : Destination

    /** Connects assistant apps on this computer to the wheel (D-084). */
    data object AssistantApps : Destination
}

/** Returns where the Back button leads: from an opened card to the card list, from anywhere else to the wheel. */
fun Destination.previous(): Destination = when (this) {
    is Destination.EditCard -> Destination.AllCards
    Destination.Pairing, Destination.AssistantApps -> Destination.Settings
    Destination.Wheel, is Destination.AddCard, Destination.AllCards, Destination.Settings -> Destination.Wheel
}
