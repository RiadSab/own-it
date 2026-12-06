package dev.sabti.againandagain.core.sync

/** A decoded reply or an expected network/protocol failure. No transport exceptions escape to the screens. */
sealed interface SyncNetworkResult<out T> {
    /** A validated reply. */
    data class Success<T>(val value: T) : SyncNetworkResult<T>

    /** Connection failed, timed out, or the computer is temporarily busy. */
    data object Unreachable : SyncNetworkResult<Nothing>

    /** The relay accepted the connection but no desktop slot was available. */
    data object DesktopOffline : SyncNetworkResult<Nothing>

    /** The relay itself could not be reached. */
    data object RelayUnavailable : SyncNetworkResult<Nothing>

    /** A reachable desktop returned a server error. */
    data object DesktopUnavailable : SyncNetworkResult<Nothing>

    /** The saved secret, code or database identity was not accepted. */
    data object Unauthorized : SyncNetworkResult<Nothing>

    /** The reply or protocol version cannot be understood. */
    data object Invalid : SyncNetworkResult<Nothing>

    /** A request or reply exceeds the protocol's message size. */
    data object TooLarge : SyncNetworkResult<Nothing>
}

/**
 * A computer the phone has paired with: its persistent identity and the fingerprint of the HTTPS certificate it
 * presented, which the phone pins from then on (D-085).
 */
data class PairedComputer(val identity: SyncIdentity, val certificateSha256: String)

/** Network boundary, with a fake implementation for deterministic client tests. */
interface SyncTransport {
    /**
     * Authenticates with the typed code or QR secret and returns the persistent identity. [certificateSha256] comes
     * from the QR code; without it, as in typed pairing, the first certificate seen is trusted and returned.
     */
    suspend fun pair(address: String, credential: String, certificateSha256: String?): SyncNetworkResult<PairedComputer>

    /** Sends one batch to the computer whose certificate is [certificateSha256] and receives its merged changes. */
    suspend fun exchange(
        address: String,
        secret: String,
        certificateSha256: String,
        request: SyncRequest,
    ): SyncNetworkResult<SyncReply>
}
