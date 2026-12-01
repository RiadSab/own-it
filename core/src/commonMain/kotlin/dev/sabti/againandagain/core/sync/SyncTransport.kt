package dev.sabti.againandagain.core.sync

/** A decoded reply or an expected network/protocol failure. No transport exceptions escape to the screens. */
sealed interface SyncNetworkResult<out T> {
    /** A validated reply. */
    data class Success<T>(val value: T) : SyncNetworkResult<T>

    /** Connection failed, timed out, or the computer is temporarily busy. */
    data object Unreachable : SyncNetworkResult<Nothing>

    /** The saved secret, code or database identity was not accepted. */
    data object Unauthorized : SyncNetworkResult<Nothing>

    /** The reply or protocol version cannot be understood. */
    data object Invalid : SyncNetworkResult<Nothing>

    /** A request or reply exceeds the protocol's message size. */
    data object TooLarge : SyncNetworkResult<Nothing>
}

/** Network boundary, with a fake implementation for deterministic client tests. */
interface SyncTransport {
    /** Authenticates with the typed code or QR secret and returns the persistent identity. */
    suspend fun pair(address: String, credential: String): SyncNetworkResult<SyncIdentity>

    /** Sends one batch and receives the desktop's merged changes. */
    suspend fun exchange(address: String, secret: String, request: SyncRequest): SyncNetworkResult<SyncReply>
}
