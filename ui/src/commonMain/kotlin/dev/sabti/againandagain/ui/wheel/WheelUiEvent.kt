package dev.sabti.againandagain.ui.wheel

/** What the user does on the wheel screen. */
sealed interface WheelUiEvent {
    /** Reveals the saved answer of the card under the pointer. */
    data class ShowAnswer(val cardId: String? = null, val mode: WheelMode? = null) : WheelUiEvent

    /** Rates the review of the card under the pointer. */
    data class Answer(val remembered: Boolean, val cardId: String? = null) : WheelUiEvent

    /** Switches between the due queue and the complete saved collection. */
    data class ChangeMode(val mode: WheelMode) : WheelUiEvent

    /** Requests navigation by a button, slider or wheel chip. */
    data class BrowseTo(val index: Int, val animated: Boolean = true) : WheelUiEvent

    /** Reports the card crossing the pointer during manual scrolling. */
    data class BrowseScrolled(val index: Int) : WheelUiEvent

    /** Reloads the cards, for example when the screen is shown again. */
    data object Refresh : WheelUiEvent
}
