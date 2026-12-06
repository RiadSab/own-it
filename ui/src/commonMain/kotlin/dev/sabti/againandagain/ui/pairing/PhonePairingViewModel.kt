package dev.sabti.againandagain.ui.pairing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sabti.againandagain.core.sync.PhonePairingResult
import dev.sabti.againandagain.core.sync.PhoneSync
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Pairs through the shared sync client; the camera stays with the current activity's composable. */
class PhonePairingViewModel(private val sync: PhoneSync) : ViewModel() {
    private val _uiState = MutableStateFlow(PhonePairingUiState())
    val uiState = _uiState.asStateFlow()

    fun onUiEvent(event: PhonePairingUiEvent) {
        if (_uiState.value.isBusy) return
        when (event) {
            is PhonePairingUiEvent.AddressChanged -> _uiState.update {
                it.copy(address = event.address, message = null)
            }

            is PhonePairingUiEvent.CodeChanged -> _uiState.update { it.copy(code = event.code.take(8), message = null) }

            PhonePairingUiEvent.Pair -> pair { sync.pair(address = _uiState.value.address, code = _uiState.value.code) }

            PhonePairingUiEvent.Scan -> Unit
        }
    }

    fun onScanned(text: String) = pair { sync.pairQr(text) }

    private fun pair(action: suspend () -> PhonePairingResult) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(isBusy = true, message = null) }
        viewModelScope.launch {
            val result = action()
            _uiState.update {
                it.copy(
                    isBusy = false,
                    code = if (result == PhonePairingResult.PAIRED) "" else it.code,
                    message = when (result) {
                        PhonePairingResult.PAIRED -> "Paired with the computer."

                        PhonePairingResult.INVALID_ADDRESS ->
                            "Type the address shown on the computer, including the port."

                        PhonePairingResult.INVALID_QR -> "This is not an own it pairing code."

                        PhonePairingResult.CODE_NOT_ACCEPTED ->
                            "Code not accepted. Open pairing on the computer and use a new code."

                        PhonePairingResult.UNREACHABLE ->
                            "Computer not reachable. Keep its app open and connect both devices " +
                                "to the same Wi-Fi."

                        PhonePairingResult.DESKTOP_OFFLINE ->
                            "Computer is offline or busy. Keep its app open and retry."

                        PhonePairingResult.RELAY_UNAVAILABLE -> "Relay unavailable. Try again or connect over Wi-Fi."

                        PhonePairingResult.DESKTOP_UNAVAILABLE -> "Computer sync is temporarily unavailable. Try again."

                        PhonePairingResult.STORAGE_UNAVAILABLE -> "Pairing could not be saved. Try again shortly."
                    },
                )
            }
        }
    }
}
