package dev.sabti.againandagain.ui.pairing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sabti.againandagain.core.sync.PairingOffer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Shows the current desktop address, QR code and typed code without putting credentials into visible text. */
class DesktopPairingViewModel(private val pairing: DesktopPairing) : ViewModel() {
    private val _uiState = MutableStateFlow(DesktopPairingUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(pairing.state, pairing.session.window) { server, window ->
                DesktopPairingUiState(
                    server.isStarting,
                    server.addresses,
                    window?.code.orEmpty(),
                    server.addresses.takeIf { it.isNotEmpty() }?.let { addresses ->
                        pairing.qrCode(
                            PairingOffer(addresses, pairing.session.identity, pairing.certificateSha256).toJson(),
                        )
                    },
                    window?.isUsed ?: false,
                    server.problem,
                )
            }.collect { _uiState.value = it }
        }
    }

    /** Opens a fresh typed-code window on each visit. */
    suspend fun open() = pairing.session.open(pairing.newCode())

    /** Stops accepting the typed code after leaving the screen. */
    suspend fun close() = pairing.session.close()

    /** Renews a used or expired code. */
    fun onUiEvent(event: DesktopPairingUiEvent) {
        when (event) {
            DesktopPairingUiEvent.RenewCode -> viewModelScope.launch { open() }
        }
    }
}
