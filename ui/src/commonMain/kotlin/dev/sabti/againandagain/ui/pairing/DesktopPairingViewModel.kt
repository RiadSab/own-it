package dev.sabti.againandagain.ui.pairing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sabti.againandagain.core.sync.PairingOffer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/** Shows the current desktop address, QR code and typed code without putting credentials into visible text. */
class DesktopPairingViewModel(private val pairing: DesktopPairing) : ViewModel() {
    private val _uiState = MutableStateFlow(DesktopPairingUiState())
    val uiState = _uiState.asStateFlow()
    private val lanCode = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            combine(
                pairing.state,
                pairing.session.window,
                pairing.relay?.route ?: flowOf(null),
                lanCode,
            ) { server, window, route, showLan ->
                val offeredRelay = route.takeUnless { showLan }
                val qrCode = if (server.isStarting || server.problem != null ||
                    (server.addresses.isEmpty() && offeredRelay == null)
                ) {
                    null
                } else {
                    pairing.qrCode(
                        PairingOffer(
                            server.addresses.take(8),
                            pairing.session.identity,
                            pairing.certificateSha256,
                            version = if (offeredRelay == null) 2 else 3,
                            relay = offeredRelay,
                        ).toJson(),
                    )
                }
                DesktopPairingUiState(
                    server.isStarting,
                    server.addresses,
                    window?.code.orEmpty(),
                    qrCode,
                    window?.isUsed ?: false,
                    server.problem,
                    offersRelay = pairing.relay != null,
                    relayEnabled = route != null,
                    showingLanCode = showLan,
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

            is DesktopPairingUiEvent.EnableRelay -> viewModelScope.launch {
                pairing.relay?.setEnabled?.invoke(event.enabled)
                lanCode.value = false
            }

            DesktopPairingUiEvent.ToggleLanCode -> lanCode.value = !lanCode.value

            DesktopPairingUiEvent.ResetRelayPairing -> viewModelScope.launch { pairing.relay?.rotate?.invoke() }
        }
    }
}
