package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.storage.CardRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Coordinates the phone's pairing and exchanges. Network calls never hold a database transaction.
 * Local changes made during a request stay pending after the upload cursor captured before it (D-056).
 */
class PhoneSync(
    private val repository: CardRepository,
    private val settings: SyncSettings,
    private val transport: SyncTransport,
    private val clock: Clock,
    relayOrigin: String? = configuredRelayOrigin,
) {
    private val lock = Mutex()
    private val _state = MutableStateFlow(PhoneSyncState())
    private var pairing: PhonePairing? = null
    private val relayTransport = relayOrigin?.let(::RelayPhoneTransport)
    private var nextDirectProbe: Instant? = null
    private val manualRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Current status, including the last successful sync even while the computer is offline. */
    val state = _state.asStateFlow()

    /** Requests a manual exchange in the visible app's scope. With the app stopped, no request is started or queued. */
    fun requestSync() {
        manualRequests.tryEmit(Unit)
    }

    /**
     * Runs only in the visible app's lifecycle: on open, after three quiet seconds following a change,
     * and every minute. Cancelling the caller stops both collectors and any request in progress (D-052).
     */
    @OptIn(FlowPreview::class)
    suspend fun runWhileOpen(): Nothing = supervisorScope {
        restore()
        launch {
            repository.changes.drop(1).debounce(3.seconds).collect { syncNow() }
        }
        launch { manualRequests.collect { syncNow() } }
        launch {
            while (isActive) {
                syncNow()
                delay(1.minutes)
            }
        }
        awaitCancellation()
    }

    /** Restores the saved pairing without making a network request. */
    suspend fun restore() = lock.withLock {
        try {
            pairing = settings.phonePairing()
            _state.value = pairing?.toState(SyncPhase.READY) ?: PhoneSyncState()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            _state.value = _state.value.copy(phase = SyncPhase.STORAGE_UNAVAILABLE)
        }
    }

    /** Pairs using an address and the desktop's typed code, then performs the first exchange. */
    suspend fun pair(address: String, code: String): PhonePairingResult {
        val normalized = normalizeSyncAddress(address) ?: return PhonePairingResult.INVALID_ADDRESS
        val credential = code.trim().let { if (it.length == 8) it.uppercase() else it }
        return finishPairing {
            savePairing(
                transport.pair(normalized, credential, null),
                addresses = listOf(normalized),
            )
        }
    }

    /** Tries direct addresses and then the configured relay for a relay-capable QR. */
    suspend fun pairQr(text: String): PhonePairingResult {
        val offer = (PairingOffer.decode(text) as? SyncDecode.Valid<PairingOffer>)?.value
            ?: return PhonePairingResult.INVALID_QR
        val addresses = offer.addresses.mapNotNull(::normalizeSyncAddress).distinct()
        return finishPairing {
            val result = routed(addresses, offer.relay, probeDirect = true) { address ->
                transport.pair(address, offer.identity.secret, offer.certificateSha256)
            }
            savePairing(result.value, addresses, offer.relay, offer.identity.databaseId, result.address)
        }
    }

    private suspend fun finishPairing(action: suspend () -> PhonePairingResult): PhonePairingResult {
        val result = lock.withLock {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                PhonePairingResult.STORAGE_UNAVAILABLE
            }
        }
        if (result == PhonePairingResult.PAIRED) syncNow()
        return result
    }

    /** Sends pending changes and receives the desktop's changes in one request. Safe to retry after interruption. */
    suspend fun syncNow() = lock.withLock {
        try {
            val peer = pairing ?: settings.phonePairing()?.also { pairing = it } ?: return@withLock
            _state.value = peer.toState(SyncPhase.SYNCING)
            val upload = repository.changesSince(peer.sentThrough)
            val addresses = (listOf(peer.address) + peer.alternatives).filter { it.isNotEmpty() }
            val request = SyncRequest(peer.identity.databaseId, peer.receivedThrough, upload.changes)
            val attempt = routed(
                addresses,
                peer.relay,
                probeDirect = nextDirectProbe?.let { clock.now() >= it } ?: true,
            ) { address ->
                transport.exchange(address, peer.identity.secret, peer.certificateSha256, request)
            }
            when (val result = attempt.value) {
                is SyncNetworkResult.Success -> {
                    val reply = result.value
                    if (reply.databaseId != peer.identity.databaseId || reply.through < peer.receivedThrough) {
                        _state.value = peer.toState(SyncPhase.PAIR_AGAIN)
                        return@withLock
                    }
                    repository.exchange(reply.changes)
                    val saved = peer.copy(
                        address = attempt.address ?: peer.address,
                        alternatives = addresses.filter { it != (attempt.address ?: peer.address) },
                        sentThrough = upload.through,
                        receivedThrough = reply.through,
                        lastSyncedAtMillis = clock.now().toEpochMilliseconds(),
                    )
                    settings.savePhonePairing(saved)
                    pairing = saved
                    _state.value = saved.toState(SyncPhase.READY).copy(viaRelay = attempt.address == null)
                }

                SyncNetworkResult.Unreachable -> _state.value = peer.toState(SyncPhase.UNREACHABLE)

                SyncNetworkResult.DesktopOffline -> _state.value = peer.toState(SyncPhase.DESKTOP_OFFLINE)

                SyncNetworkResult.RelayUnavailable -> _state.value = peer.toState(SyncPhase.RELAY_UNAVAILABLE)

                SyncNetworkResult.DesktopUnavailable -> _state.value = peer.toState(SyncPhase.DESKTOP_UNAVAILABLE)

                SyncNetworkResult.Unauthorized -> _state.value = peer.toState(SyncPhase.PAIR_AGAIN)

                SyncNetworkResult.Invalid -> _state.value = peer.toState(SyncPhase.INVALID_PROTOCOL)

                SyncNetworkResult.TooLarge -> _state.value = peer.toState(SyncPhase.TOO_LARGE)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            _state.value = _state.value.copy(phase = SyncPhase.STORAGE_UNAVAILABLE)
        }
    }

    private suspend fun savePairing(
        result: SyncNetworkResult<PairedComputer>,
        addresses: List<String>,
        relay: RelayRoute? = null,
        expectedDatabaseId: String? = null,
        workingAddress: String? = null,
    ): PhonePairingResult = when (result) {
        is SyncNetworkResult.Success -> {
            val computer = result.value
            if (expectedDatabaseId != null && computer.identity.databaseId != expectedDatabaseId) {
                PhonePairingResult.CODE_NOT_ACCEPTED
            } else {
                val address = workingAddress ?: addresses.firstOrNull().orEmpty()
                val old = (pairing ?: settings.phonePairing())?.takeIf { it.identity == computer.identity }
                val peer = (old ?: PhonePairing(address, computer.identity)).copy(
                    address = address,
                    certificateSha256 = computer.certificateSha256,
                    relay = relay,
                    alternatives = addresses.filter { it != address },
                )
                settings.savePhonePairing(peer)
                pairing = peer
                _state.value = peer.toState(SyncPhase.READY)
                PhonePairingResult.PAIRED
            }
        }

        SyncNetworkResult.Unreachable -> PhonePairingResult.UNREACHABLE

        SyncNetworkResult.DesktopOffline -> PhonePairingResult.DESKTOP_OFFLINE

        SyncNetworkResult.RelayUnavailable -> PhonePairingResult.RELAY_UNAVAILABLE

        SyncNetworkResult.DesktopUnavailable -> PhonePairingResult.DESKTOP_UNAVAILABLE

        SyncNetworkResult.Unauthorized, SyncNetworkResult.Invalid, SyncNetworkResult.TooLarge ->
            PhonePairingResult.CODE_NOT_ACCEPTED
    }

    private suspend fun <T> routed(
        addresses: List<String>,
        relay: RelayRoute?,
        probeDirect: Boolean,
        exchange: suspend (String) -> SyncNetworkResult<T>,
    ): Routed<T> {
        if (relay == null || relayTransport == null) return direct(addresses, exchange)
        if (probeDirect) {
            val attempt = withTimeoutOrNull(2.seconds) { direct(addresses, exchange, 700) }
            if (attempt != null && attempt.value != SyncNetworkResult.Unreachable) {
                nextDirectProbe = null
                return attempt
            }
        }
        val result = relayTransport.request(relay, exchange)
        nextDirectProbe = if (result is SyncNetworkResult.Success) clock.now() + 2.minutes else null
        return Routed(result, null)
    }

    private suspend fun <T> direct(
        addresses: List<String>,
        exchange: suspend (String) -> SyncNetworkResult<T>,
        perAddressMillis: Long? = null,
    ): Routed<T> {
        for (address in addresses) {
            val result = if (perAddressMillis == null) {
                exchange(address)
            } else {
                withTimeoutOrNull(perAddressMillis) { exchange(address) } ?: SyncNetworkResult.Unreachable
            }
            if (result != SyncNetworkResult.Unreachable) return Routed(result, address)
        }
        return Routed(SyncNetworkResult.Unreachable, null)
    }

    private data class Routed<T>(val value: SyncNetworkResult<T>, val address: String?)
}

private fun PhonePairing.toState(phase: SyncPhase): PhoneSyncState = PhoneSyncState(
    phase,
    address.ifEmpty { null },
    lastSyncedAtMillis?.let(Instant::fromEpochMilliseconds),
)
