package dev.sabti.againandagain.ui.sync

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sabti.againandagain.core.sync.PhoneSync
import dev.sabti.againandagain.core.sync.PhoneSyncState
import dev.sabti.againandagain.core.sync.SyncPhase
import kotlinx.coroutines.launch
import kotlin.time.Duration

/** The phone's sync status and manual actions, visible on every screen. */
@Composable
fun PhoneSyncBar(sync: PhoneSync, utcOffset: Duration, onPair: () -> Unit, modifier: Modifier = Modifier) {
    val state by sync.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    PhoneSyncBar(state, utcOffset, onSync = { scope.launch { sync.syncNow() } }, onPair = onPair, modifier = modifier)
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
    Row(modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            syncStatusLabel(state, utcOffset),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
        )
        if (state.phase != SyncPhase.UNPAIRED) {
            TextButton(onClick = onSync, enabled = state.phase != SyncPhase.SYNCING) { Text("Sync now") }
        }
        if (state.phase in listOf(SyncPhase.UNPAIRED, SyncPhase.PAIR_AGAIN, SyncPhase.UNREACHABLE)) {
            TextButton(onClick = onPair) { Text(if (state.phase == SyncPhase.UNPAIRED) "Pair" else "Pair again") }
        }
    }
}
