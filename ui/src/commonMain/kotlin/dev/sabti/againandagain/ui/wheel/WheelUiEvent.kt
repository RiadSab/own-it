package dev.sabti.againandagain.ui.wheel

/** What the user does on the wheel screen. */
sealed interface WheelUiEvent {
    /** Reveals the saved answer of the card under the pointer. */
    data object ShowAnswer : WheelUiEvent

    /** Rates the review of the card under the pointer. */
    data class Answer(val remembered: Boolean) : WheelUiEvent

    /** Reloads the cards, for example when the screen is shown again. */
    data object Refresh : WheelUiEvent
}
