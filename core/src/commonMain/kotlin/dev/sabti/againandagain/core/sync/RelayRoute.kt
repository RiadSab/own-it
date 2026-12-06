package dev.sabti.againandagain.core.sync

import kotlinx.serialization.Serializable

/**
 * How a phone reaches its desktop through the relay (D-099). Both fields travel in the QR code; the token opens the
 * tunnel, not the wheel, which stays behind the desktop's pinned certificate and bearer secret.
 *
 * @property room the SHA-256 digest that names the desktop's slot on the relay, as 64 lowercase hex digits.
 * @property token the phone's attachment credential: 32 random bytes in URL-safe Base64 without padding.
 */
@Serializable
data class RelayRoute(val room: String, val token: String) {
    /** Whether both fields have the exact shape the relay accepts. */
    fun isValid(): Boolean = RelayWire.digest.matches(room) && RelayWire.credential.matches(token)
}

/** The relay's wire protocol, version 1: its path prefix, frame limit, control words and credential shapes. */
object RelayWire {
    const val PREFIX = "/v1"
    const val FRAME_BYTES = 16 * 1024
    const val GO = "go"
    const val OFFLINE = "offline"
    const val DENIED = "denied"
    const val BUSY = "busy"
    const val HELLO = "ready"
    val digest = Regex("[a-f0-9]{64}")
    val credential = Regex("[A-Za-z0-9_-]{43}")
}
