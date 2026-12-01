package dev.sabti.againandagain.core.sync

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** An 8-character typed code, valid only while the desktop pairing screen is open, for at most five minutes. */
data class PairingWindow(val code: String, val expiresAt: Instant, val isUsed: Boolean = false)

/** Checks every pairing attempt against the secret or a short-lived typed code (D-050, D-051). */
class PairingSession(val identity: SyncIdentity, private val clock: Clock) {
    private val lock = Mutex()
    private val _window = MutableStateFlow<PairingWindow?>(null)
    private var failures = 0

    /** The currently displayed code, or `null` when pairing is closed. */
    val window: StateFlow<PairingWindow?> = _window.asStateFlow()

    /** Opens or renews the pairing screen with a securely generated [code]. */
    suspend fun open(code: String) = lock.withLock {
        failures = 0
        _window.value = PairingWindow(code, clock.now() + 5.minutes)
    }

    /** Stops accepting the typed code when the screen closes. Existing paired phones keep their secret. */
    suspend fun close() = lock.withLock { _window.value = null }

    /** Whether this header carries the persistent bearer secret. */
    fun acceptsSync(authorization: String?): Boolean = authorization == "Bearer ${identity.secret}"

    /** Checks the QR secret, or consumes a valid typed code. Ten wrong codes close the current window. */
    suspend fun acceptsPairing(authorization: String?): Boolean = lock.withLock {
        if (acceptsSync(authorization)) return@withLock true
        val current = _window.value ?: return@withLock false
        if (current.isUsed || clock.now() >= current.expiresAt || failures >= 10) return@withLock false
        if (authorization != "Bearer ${current.code}") {
            failures++
            return@withLock false
        }
        _window.value = current.copy(isUsed = true)
        true
    }
}
