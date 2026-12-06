package dev.sabti.againandagain.core.sync

import kotlin.time.Instant

/**
 * The calm status shown on the phone. Credentials never belong in UI state.
 *
 * @property viaRelay whether the last successful exchange went through the relay (D-099), or `null` before one.
 */
data class PhoneSyncState(
    val phase: SyncPhase = SyncPhase.UNPAIRED,
    val address: String? = null,
    val lastSyncedAt: Instant? = null,
    val viaRelay: Boolean? = null,
)

/** Expected states of phone sync. */
enum class SyncPhase {
    /** No computer has been paired. */
    UNPAIRED,

    /** Paired, with no request running. */
    READY,

    /** A request is in progress. */
    SYNCING,

    /** The computer could not be reached; local changes stay pending. */
    UNREACHABLE,

    /** The relay answered, but the desktop app is not open or not registered (D-099). */
    DESKTOP_OFFLINE,

    /** Neither the computer nor the relay could be reached. */
    RELAY_UNAVAILABLE,

    /** The computer answered with a server error. */
    DESKTOP_UNAVAILABLE,

    /** The saved credentials or database identity are no longer accepted. */
    PAIR_AGAIN,

    /** The two apps do not understand the same messages. */
    INVALID_PROTOCOL,

    /** A batch exceeds the protocol size limit. */
    TOO_LARGE,

    /** Local storage could not be read or written; cursors have not advanced. */
    STORAGE_UNAVAILABLE,
}

/** The result of a typed or scanned pairing attempt. */
enum class PhonePairingResult {
    /** The authenticated computer was saved. */
    PAIRED,

    /** The typed address is not an IPv4 address or localhost with a port. */
    INVALID_ADDRESS,

    /** The scan is not a supported pairing offer. */
    INVALID_QR,

    /** The code, secret or expected computer identity was not accepted. */
    CODE_NOT_ACCEPTED,

    /** None of the computer's addresses could be reached. */
    UNREACHABLE,

    /** The relay answered, but the desktop app is not open or not registered. */
    DESKTOP_OFFLINE,

    /** Neither the computer nor the relay could be reached. */
    RELAY_UNAVAILABLE,

    /** The computer answered with a server error. */
    DESKTOP_UNAVAILABLE,

    /** The pairing could not be saved locally. */
    STORAGE_UNAVAILABLE,
}
