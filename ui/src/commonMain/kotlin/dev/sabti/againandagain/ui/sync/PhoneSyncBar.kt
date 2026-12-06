package dev.sabti.againandagain.ui.sync

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sabti.againandagain.core.sync.PhoneSync
import dev.sabti.againandagain.core.sync.PhoneSyncState
import dev.sabti.againandagain.core.sync.SyncPhase
import kotlin.time.Duration

/** The phone's sync status and manual actions, visible on every screen. */
@Composable
fun PhoneSyncBar(sync: PhoneSync, utcOffset: Duration, onPair: () -> Unit, modifier: Modifier = Modifier) {
    val state by sync.state.collectAsStateWithLifecycle()
    PhoneSyncBar(state, utcOffset, onSync = sync::requestSync, onPair = onPair, modifier = modifier)
}

/** Status and actions for a given state, used by previews and tests. */
@Composable
fun PhoneSyncBar(
    state: PhoneSyncState,
    utcOffset: Duration,
    onSync: () -> Unit,
    onPair: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .padding(end = 8.dp)
                    .size(8.dp)
                    .background(phaseColor(state.phase), CircleShape),
            )
            Text(
                syncStatusLabel(state, utcOffset),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.phase != SyncPhase.UNPAIRED) {
                TextButton(onClick = onSync, enabled = state.phase != SyncPhase.SYNCING) { Text("Sync now") }
            }
            if (state.phase in listOf(SyncPhase.UNPAIRED, SyncPhase.PAIR_AGAIN, SyncPhase.UNREACHABLE)) {
                TextButton(onClick = onPair) { Text(if (state.phase == SyncPhase.UNPAIRED) "Pair" else "Pair again") }
            }
        }
    }
}

/** Teal when ready, amber while syncing, grey when not paired, and red when sync needs attention. */
@Composable
private fun phaseColor(phase: SyncPhase): Color = when (phase) {
    SyncPhase.READY -> MaterialTheme.colorScheme.primary

    SyncPhase.SYNCING -> MaterialTheme.colorScheme.tertiary

    SyncPhase.UNPAIRED -> MaterialTheme.colorScheme.outline

    SyncPhase.UNREACHABLE,
    SyncPhase.DESKTOP_OFFLINE,
    SyncPhase.RELAY_UNAVAILABLE,
    SyncPhase.DESKTOP_UNAVAILABLE,
    SyncPhase.PAIR_AGAIN,
    SyncPhase.INVALID_PROTOCOL,
    SyncPhase.TOO_LARGE,
    SyncPhase.STORAGE_UNAVAILABLE,
    -> MaterialTheme.colorScheme.error
}
