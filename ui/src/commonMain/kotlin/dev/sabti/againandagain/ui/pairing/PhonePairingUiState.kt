package dev.sabti.againandagain.ui.pairing

/** The phone's pairing form. The typed code is temporary and is never saved as a sync credential. */
data class PhonePairingUiState(
    val address: String = "",
    val code: String = "",
    val isBusy: Boolean = false,
    val message: String? = null,
)

/** What the user does on the phone pairing screen. */
sealed interface PhonePairingUiEvent {
    data class AddressChanged(val address: String) : PhonePairingUiEvent
    data class CodeChanged(val code: String) : PhonePairingUiEvent
    data object Pair : PhonePairingUiEvent
    data object Scan : PhonePairingUiEvent
}
