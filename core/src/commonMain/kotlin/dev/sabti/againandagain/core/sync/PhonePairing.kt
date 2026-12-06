package dev.sabti.againandagain.core.sync

import kotlinx.serialization.Serializable

/**
 * Device-local pairing and the two acknowledged sequence cursors. This is never part of a card batch.
 *
 * @property certificateSha256 the pinned fingerprint of the computer's HTTPS certificate (D-085); empty in pairings
 * saved before HTTPS, which have to pair again.
 */
@Serializable
data class PhonePairing(
    val address: String,
    val identity: SyncIdentity,
    val certificateSha256: String = "",
    val sentThrough: Long = 0,
    val receivedThrough: Long = 0,
    val lastSyncedAtMillis: Long? = null,
    val relay: RelayRoute? = null,
    val alternatives: List<String> = emptyList(),
)
