package dev.sabti.againandagain.ui.pairing

/** Opens the platform camera scanner. `null` means cancelled or unavailable; typed pairing remains available. */
interface QrScanner {
    suspend fun scan(): String?
}
