package dev.sabti.againandagain.ui.sync

import dev.sabti.againandagain.core.sync.PhoneSyncState
import dev.sabti.againandagain.core.sync.SyncPhase
import kotlin.time.Duration

/** A calm status line, retaining the last success while the computer is offline. */
fun syncStatusLabel(state: PhoneSyncState, utcOffset: Duration): String {
    val last = state.lastSyncedAt?.let { "last synced ${(it + utcOffset).toString().take(16).replace('T', ' ')}" }
    return when (state.phase) {
        SyncPhase.UNPAIRED -> "Pair a computer to sync cards."
        SyncPhase.READY -> last?.replaceFirstChar { it.uppercase() } ?: "Ready to sync."
        SyncPhase.SYNCING -> "Syncing…"
        SyncPhase.UNREACHABLE -> listOfNotNull("Computer not reachable", last).joinToString(", ")
        SyncPhase.PAIR_AGAIN -> "Pair again with the computer. Your cards are kept."
        SyncPhase.INVALID_PROTOCOL -> "Update both apps to the same version to sync."
        SyncPhase.TOO_LARGE -> "There is too much data for one sync. Your changes are kept."
        SyncPhase.STORAGE_UNAVAILABLE -> "Sync is not available. Try again shortly."
    }
}
