package dev.sabti.againandagain.core.sync

import kotlinx.serialization.Serializable

/** Device-local pairing and the two acknowledged sequence cursors. This is never part of a card batch. */
@Serializable
data class PhonePairing(
    val address: String,
    val identity: SyncIdentity,
    val sentThrough: Long = 0,
    val receivedThrough: Long = 0,
    val lastSyncedAtMillis: Long? = null,
)
