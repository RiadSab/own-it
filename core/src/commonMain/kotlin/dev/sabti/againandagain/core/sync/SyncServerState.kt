package dev.sabti.againandagain.core.sync

/** State of the desktop's local server, shown by the shared pairing screen. */
data class SyncServerState(
    val isStarting: Boolean = true,
    val addresses: List<String> = emptyList(),
    val problem: String? = null,
)
