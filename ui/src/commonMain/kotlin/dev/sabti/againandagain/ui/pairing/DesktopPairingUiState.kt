package dev.sabti.againandagain.ui.pairing

/** What the desktop pairing screen shows; the secret is drawn only inside [qrCode]. */
data class DesktopPairingUiState(
    val isStarting: Boolean = true,
    val addresses: List<String> = emptyList(),
    val code: String = "",
    val qrCode: QrCode? = null,
    val isCodeUsed: Boolean = false,
    val problem: String? = null,
)

/** What the user does on the desktop pairing screen. */
sealed interface DesktopPairingUiEvent {
    /** Replaces the temporary typed code. */
    data object RenewCode : DesktopPairingUiEvent
}
