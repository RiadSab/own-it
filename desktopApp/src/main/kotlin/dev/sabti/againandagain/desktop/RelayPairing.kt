package dev.sabti.againandagain.desktop

import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.sync.DesktopRelay
import dev.sabti.againandagain.core.sync.LocalSyncServer
import dev.sabti.againandagain.core.sync.RelayRoute
import dev.sabti.againandagain.core.sync.SyncSettings
import dev.sabti.againandagain.core.sync.newRelayCredential
import dev.sabti.againandagain.ui.pairing.DesktopRelayControls
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Owns the desktop registration separately from the pairing screen and the MCP process. */
internal suspend fun relayPairing(
    origin: String,
    settings: SettingRepository,
    syncSettings: SyncSettings,
    syncServer: LocalSyncServer,
    scope: CoroutineScope,
): DesktopRelayControls {
    val lock = Mutex()
    val relay = MutableStateFlow<DesktopRelay?>(null)
    val route = MutableStateFlow<RelayRoute?>(null)
    fun update(credentials: Pair<String, String>?) {
        relay.value = credentials?.let { (registration, token) ->
            DesktopRelay(origin, LocalSyncServer.DEFAULT_SYNC_PORT, registration, token)
        }
        route.value = relay.value?.route
    }
    if (settings.localValue(RELAY_ENABLED) == "true") update(syncSettings.desktopRelayCredentials(::newRelayCredential))
    scope.launch {
        val listener = syncServer.state.first { !it.isStarting }
        if (listener.problem == null) relay.collectLatest { it?.run() }
    }
    return DesktopRelayControls(
        route,
        setEnabled = { enabled ->
            lock.withLock {
                val credentials = if (enabled) syncSettings.desktopRelayCredentials(::newRelayCredential) else null
                settings.saveLocalValue(RELAY_ENABLED, enabled.toString())
                update(credentials)
            }
        },
        rotate = {
            lock.withLock {
                if (relay.value != null) update(syncSettings.rotateDesktopRelayCredentials(::newRelayCredential))
            }
        },
    )
}

private const val RELAY_ENABLED = "sync_relay_enabled"
