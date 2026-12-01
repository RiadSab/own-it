package dev.sabti.againandagain.ui.pairing

import dev.sabti.againandagain.core.sync.PairingSession
import dev.sabti.againandagain.core.sync.SyncServerState
import kotlinx.coroutines.flow.StateFlow

/** The desktop's listener and the two platform operations needed by its shared pairing screen. */
data class DesktopPairing(
    val state: StateFlow<SyncServerState>,
    val session: PairingSession,
    val newCode: () -> String,
    val qrCode: (String) -> QrCode,
)

/** A square QR matrix, including the white margin, independent of platform image types. */
data class QrCode(val rows: List<List<Boolean>>)
