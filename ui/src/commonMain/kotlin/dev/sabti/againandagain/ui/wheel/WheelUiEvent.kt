package dev.sabti.againandagain.ui.wheel

/** What the user does on the wheel screen. */
sealed interface WheelUiEvent {
    data class ShowAnswer(val cardId: String) : WheelUiEvent
    data class Answer(val remembered: Boolean, val cardId: String) : WheelUiEvent
    data class Select(val index: Int, val animated: Boolean = true) : WheelUiEvent
    data class Scrolled(val index: Int) : WheelUiEvent
    data object NextDue : WheelUiEvent
    data class Refresh(val selectCardId: String? = null) : WheelUiEvent
}
